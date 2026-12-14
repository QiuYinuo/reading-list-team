"""Real Netty/SQLite + CLI process checks; no third-party Python packages."""
import argparse
import json
import os
from pathlib import Path
import socket
import shutil
import subprocess
import tempfile
import threading
import time
import unittest
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROOT = Path(__file__).resolve().parents[1]
JAVA = str(Path(os.environ['JAVA_HOME']) / 'bin/java') if os.environ.get('JAVA_HOME') else 'java'
HTTP = urllib.request.build_opener(urllib.request.ProxyHandler({}))
REPORT_DIRECTORY = ROOT / 'client/build/reports/backend-integration'


def jar(module):
    directory = ROOT / module / 'build/install' / module / 'lib'
    return next(directory.glob(f'{module}-*.jar'))


def free_port():
    with socket.socket() as handle:
        handle.bind(('127.0.0.1', 0))
        return handle.getsockname()[1]


class BackendIntegration(unittest.TestCase):
    def setUp(self):
        self.workspace = tempfile.TemporaryDirectory(prefix='reading-integration-')
        self.addCleanup(self.workspace.cleanup)
        self.directory = Path(self.workspace.name)
        self.evidence = REPORT_DIRECTORY / self._testMethodName
        self.evidence.mkdir(parents=True, exist_ok=True)
        self.transcript = self.evidence / 'commands.jsonl'
        self.transcript.write_text('', encoding='utf-8')
        self.port = free_port()
        self.url = f'http://127.0.0.1:{self.port}'
        self.server = None
        self.log = open(self.directory / 'server.log', 'wb')
        self.addCleanup(self.log.close)
        self.addCleanup(self.stop)
        self.addCleanup(self.save_log)
        self.start()

    def save_log(self):
        self.stop()
        self.log.flush()
        shutil.copyfile(self.directory / 'server.log', self.evidence / 'server.log')

    def start(self):
        environment = os.environ.copy()
        environment.pop('JAVA_TOOL_OPTIONS', None)
        environment.pop('JDK_JAVA_OPTIONS', None)
        environment.update(READING_LIST_HOST='127.0.0.1', READING_LIST_PORT=str(self.port),
                           READING_LIST_DB=str(self.directory / 'books.db'))
        self.server = subprocess.Popen([JAVA, '-Dfile.encoding=UTF-8', '-jar', str(jar('server'))], cwd=self.directory,
                                       env=environment, stdout=self.log, stderr=subprocess.STDOUT)
        deadline = time.monotonic() + 30
        while time.monotonic() < deadline:
            if self.server.poll() is not None:
                self.fail('Backend exited: ' + (self.directory / 'server.log').read_text(errors='replace'))
            try:
                with HTTP.open(self.url + '/health', timeout=1) as response:
                    if json.load(response) == {'status': 'ok'}:
                        return
            except (OSError, urllib.error.URLError):
                time.sleep(0.1)
        self.fail('Backend health readiness timed out')

    def stop(self):
        if self.server and self.server.poll() is None:
            self.server.terminate()
            try:
                self.server.wait(timeout=10)
            except subprocess.TimeoutExpired:
                self.server.kill()
                self.server.wait(timeout=5)

    def cli(self, *args, code=0, server=None):
        environment = os.environ.copy()
        environment.pop('JAVA_TOOL_OPTIONS', None)
        environment.pop('JDK_JAVA_OPTIONS', None)
        result = subprocess.run([JAVA, '-Dfile.encoding=UTF-8', '-jar', str(jar('client')), '--server', server or self.url, *args],
                                cwd=self.directory, env=environment, capture_output=True,
                                encoding='utf-8', timeout=20)
        with self.transcript.open('a', encoding='utf-8') as record:
            record.write(json.dumps(dict(args=args, exit=result.returncode, stdout=result.stdout,
                                        stderr=result.stderr), ensure_ascii=False) + '\n')
        self.assertEqual(code, result.returncode, (args, result.stdout, result.stderr))
        if code:
            self.assertEqual('', result.stdout)
            self.assertTrue(result.stderr.strip())
            self.assertNotIn('Exception', result.stderr)
        else:
            self.assertEqual('', result.stderr)
        return result

    def data(self, *args):
        return json.loads(self.cli(*args).stdout)

    def raw(self, method, path, body=None, status=200):
        request = urllib.request.Request(self.url + path, method=method,
            data=body.encode() if body is not None else None, headers={'Content-Type': 'application/json'})
        try:
            response = HTTP.open(request, timeout=5)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            self.assertEqual(status, response.status)
            return response.read().decode()

    def test_all_commands_restart_and_atomic_validation(self):
        self.assertIn('API v1.0', self.cli('help').stdout)
        self.assertIn('API v1.0', self.cli('add', '--help').stdout)
        self.assertEqual([], self.data('list'))
        self.assertEqual(dict(books=0, finished=0, readPages=0, totalPages=0), self.data('stats'))
        first = self.data('add', '--title', '--help', '--author', 'Mira Reed', '--pages', '120')
        second = self.data('add', '--title', '海 & sky+moon/星?', '--author', 'River Quill', '--pages', '80')
        a, b = str(first['id']), str(second['id'])
        self.assertEqual('--help', first['title'])
        self.assertEqual(first, self.data('show', a))
        edited = self.data('edit', a, '--title', 'Paper Tides', '--priority', '5', '--planned', '2028-02-29')
        self.assertEqual(('Paper Tides', 5, '2028-02-29'),
                         (edited['title'], edited['priority'], edited['planned']))
        self.assertEqual('reading', self.data('progress', a, '--read', '30')['status'])
        self.assertEqual(4, self.data('rate', a, '--rating', '4')['rating'])
        self.assertEqual([first['id']], [book['id'] for book in self.data('list', '--status', 'reading')])
        self.assertEqual([second], self.data('search', '--query', '海 & sky+moon/星?'))
        self.assertEqual([second], self.data('search', '--query', 'River Quill', '--status', 'unread'))
        self.assertEqual([first['id'], second['id']], [book['id'] for book in self.data('next', '--limit', '2')])
        self.assertEqual(first['id'], self.data('next')[0]['id'])
        self.assertEqual(dict(books=2, finished=0, readPages=30, totalPages=200), self.data('stats'))
        saved = self.data('show', a)
        self.assertIn('HTTP 400', self.cli('edit', a, '--title', 'Must not persist', '--pages', '10', code=2).stderr)
        self.assertEqual(saved, self.data('show', a), 'Invalid merged PATCH must be atomic')
        self.stop()
        self.assertTrue((self.directory / 'books.db').is_file())
        self.start()
        self.assertEqual(saved, self.data('show', a), 'Fields must survive a new backend process')
        self.assertEqual(second, self.data('show', b))
        self.assertIsNone(self.data('rate', a, '--clear-rating')['rating'])
        cleared = self.data('edit', a, '--clear-planned')
        self.assertIsNone(cleared['planned'])
        self.assertEqual(30, cleared['read'], 'Omitted read must remain unchanged')
        self.assertEqual('unread', self.data('progress', a, '--read', '0')['status'])
        self.assertEqual('finished', self.data('progress', a, '--read', '120')['status'])
        self.assertEqual([second], self.data('next', '--limit', '2'))
        self.assertEqual(dict(books=2, finished=1, readPages=120, totalPages=200), self.data('stats'))
        self.assertEqual('', self.raw('DELETE', '/books/' + b, status=204))
        self.assertIn('Book removed.', self.cli('remove', a).stdout)
        self.assertIn('HTTP 404', self.cli('show', a, code=2).stderr)
        self.assertIn('HTTP 404', self.cli('remove', a, code=2).stderr)
        self.assertEqual([], self.data('list'))
        self.stop()
        self.start()
        self.assertEqual([], self.data('list'), 'Deletion must survive restart')
        later = self.data('add', '--title', 'Later', '--author', 'Mira', '--pages', '1')
        self.assertGreater(later['id'], second['id'], 'Deleted IDs must not be reused')

    def test_invalid_requests_and_unavailable_service(self):
        book = self.data('add', '--title', 'Stable', '--author', 'Mira', '--pages', '100')
        path = '/books/' + str(book['id'])
        invalid = ['{', '{"unknown":1}', '{"title":null}', '{"id":9}', '{"status":"finished"}',
                   '{"planned":"2027-02-29"}', '{"rating":6}', '{"read":101}']
        for body in invalid:
            with self.subTest(body=body):
                self.assertEqual('VALIDATION_ERROR', json.loads(self.raw('PATCH', path, body, 400))['code'])
                self.assertEqual(book, self.data('show', str(book['id'])))
        self.assertEqual(book, json.loads(self.raw('PATCH', path, '{}')))
        for args in [('show', '0'), ('progress', str(book['id']), '--read', '-1'),
                     ('add', '--title', 'T', '--author', 'A', '--pages', '0')]:
            self.cli(*args, code=2)
        self.assertIn('HTTP 404', self.cli('show', '9223372036854775807', code=2).stderr)
        self.stop()
        self.assertIn('Cannot reach server', self.cli('list', code=3).stderr)
        self.assertIn('API v1.0', self.cli('help').stdout)

    def test_non_json_gateway_error(self):
        # The real backend emits JSON errors; a separate gateway fixture exercises HTML failure handling.
        class Gateway(BaseHTTPRequestHandler):
            def do_GET(self):
                body = b'<html>Bad gateway</html>'
                self.send_response(502)
                self.send_header('Content-Type', 'text/html')
                self.send_header('Content-Length', str(len(body)))
                self.end_headers()
                self.wfile.write(body)

            def log_message(self, *args):
                pass

        gateway = ThreadingHTTPServer(('127.0.0.1', 0), Gateway)
        thread = threading.Thread(target=gateway.serve_forever, daemon=True)
        thread.start()
        try:
            result = self.cli('list', code=3, server=f'http://127.0.0.1:{gateway.server_port}')
            self.assertIn('HTTP 502: Unexpected server response.', result.stderr)
            self.assertIn('API v1.0', self.cli('help', server=f'http://127.0.0.1:{gateway.server_port}').stdout)
        finally:
            gateway.shutdown()
            gateway.server_close()
            thread.join(timeout=5)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--report', type=Path, required=True)
    options = parser.parse_args()
    REPORT_DIRECTORY = options.report.resolve().parent
    options.report.parent.mkdir(parents=True, exist_ok=True)
    with options.report.open('w', encoding='utf-8') as report:
        class Tee:
            def write(self, value):
                print(value, end='', flush=True)
                report.write(value)

            def flush(self):
                report.flush()

        suite = unittest.defaultTestLoader.loadTestsFromTestCase(BackendIntegration)
        outcome = unittest.TextTestRunner(stream=Tee(), verbosity=2).run(suite)
    raise SystemExit(0 if outcome.wasSuccessful() else 1)
