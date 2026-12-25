"""Test di upload_draft.py con un finto Google Play in locale (nessuna rete): python3 tools/play/test_upload_draft.py"""
import base64
import contextlib
import copy
import glob
import hashlib
import io
import json
import os
import subprocess
import tempfile
import threading
import unittest
from http.server import BaseHTTPRequestHandler, HTTPServer
from unittest import mock

import upload_draft as u

LIVE = {'name': '0.5.5', 'versionCodes': ['38'], 'status': 'completed'}
NOTES = '<it-IT>\n• Ciao\n</it-IT>\n<en-US>\n• Hello\n</en-US>\n'


class FakePlay(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def reply(self, body, code=200):
        data = json.dumps(body).encode()
        self.send_response(code)
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def handle_any(self):
        s = self.server
        body = self.rfile.read(int(self.headers.get('Content-Length') or 0))
        path = self.path
        s.calls.append((self.command, path))
        if path == '/token':
            s.assertion = body.decode()
            return self.reply({'access_token': 'gettone'})
        if self.headers.get('Authorization') != 'Bearer gettone':
            return self.reply({'error': {'message': 'no'}}, 401)
        if s.denied:
            return self.reply({'error': {'message': 'The caller does not have permission'}}, 403)
        if path.endswith('/edits'):
            s.edit = copy.deepcopy(s.live)
            return self.reply({'id': 'e1'})
        if '/bundles' in path and self.command == 'GET':
            return self.reply({'bundles': s.bundles} if s.bundles else {})
        if path.startswith('/upload/'):
            return self.reply({'versionCode': s.code, 'sha256': hashlib.sha256(body).hexdigest()})
        if path.endswith('/tracks/production'):
            if self.command == 'PUT':
                sent = json.loads(body)['releases']
                s.edit = [r for r in sent if r['status'] == 'draft'] if s.drops_live else sent
            return self.reply({'track': 'production', 'releases': s.edit})
        if ':commit' in path:
            if s.in_review:
                return self.reply({'error': {'message': 'Changes are already in review.'}}, 400)
            s.live = s.edit
            return self.reply({'id': 'e1'})
        if self.command == 'DELETE':
            self.send_response(204)
            self.end_headers()
            return None
        return self.reply({'error': {'message': path}}, 404)

    do_GET = do_POST = do_PUT = do_DELETE = handle_any


class UploadTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.key = subprocess.run(['openssl', 'genpkey', '-algorithm', 'RSA', '-pkeyopt', 'rsa_keygen_bits:2048'],
                                 capture_output=True, check=True).stdout.decode()

    def setUp(self):
        self.server = HTTPServer(('127.0.0.1', 0), FakePlay)
        s = self.server
        s.calls, s.bundles, s.live, s.code = [], [], [copy.deepcopy(LIVE)], 39
        s.denied = s.in_review = s.drops_live = False
        threading.Thread(target=s.serve_forever, daemon=True).start()
        self.addCleanup(s.server_close)
        self.addCleanup(s.shutdown)

    def play(self):
        base = f'http://127.0.0.1:{self.server.server_port}'
        return u.Play('robot@example.com', self.key, api=base, token_url=base + '/token')

    def upload(self):
        return u.upload_draft(self.play(), b'finto aab', 39, '0.5.6', u.parse_notes(NOTES))

    def did(self, method, part):
        return any(m == method and part in p for m, p in self.server.calls)

    def assertUntouched(self, live):
        self.assertEqual(live, self.server.live)
        self.assertTrue(self.did('DELETE', '/edits/e1'))

    def test_draft_is_added_and_live_release_stays(self):
        self.assertIn('Non è pubblicata', self.upload())
        live, draft = self.server.live
        self.assertEqual(LIVE, live)
        self.assertEqual(('draft', ['39'], '0.5.6'), (draft['status'], draft['versionCodes'], draft['name']))
        self.assertEqual(['it-IT', 'en-US'], [n['language'] for n in draft['releaseNotes']])
        self.assertTrue(self.did('POST', ':commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW'))

    def test_signature_is_valid(self):
        self.play()
        from urllib.parse import parse_qs
        body, _, sig = parse_qs(self.server.assertion)['assertion'][0].rpartition('.')
        with tempfile.TemporaryDirectory() as d:
            pub = subprocess.run(['openssl', 'pkey', '-pubout'], input=self.key.encode(), capture_output=True).stdout
            for name, data in (('pub', pub), ('sig', base64.urlsafe_b64decode(sig + '==')), ('body', body.encode())):
                with open(f'{d}/{name}', 'wb') as f:
                    f.write(data)
            ok = subprocess.run(['openssl', 'dgst', '-sha256', '-verify', f'{d}/pub', '-signature', f'{d}/sig', f'{d}/body'],
                                capture_output=True)
        self.assertEqual(0, ok.returncode)

    def test_review_in_progress_is_not_cancelled(self):
        self.server.in_review = True
        with self.assertRaisesRegex(u.PlayError, 'revisione in corso'):
            self.upload()
        self.assertUntouched([LIVE])

    def test_stops_if_live_release_would_change(self):
        self.server.drops_live = True
        with self.assertRaisesRegex(u.PlayError, 'annullato'):
            self.upload()
        self.assertFalse(self.did('POST', ':commit'))
        self.assertUntouched([LIVE])

    def test_wrong_file_is_not_committed(self):
        self.server.code = 12
        with self.assertRaisesRegex(u.PlayError, 'file diverso'):
            self.upload()
        self.assertUntouched([LIVE])

    def test_bundle_already_on_play(self):
        self.server.bundles = [{'versionCode': 39, 'sha256': hashlib.sha256(b'finto aab').hexdigest()}]
        self.upload()
        self.assertFalse(self.did('POST', '/upload/'))
        self.server.live, self.server.bundles = [LIVE], [{'versionCode': 39, 'sha256': 'altro'}]
        with self.assertRaisesRegex(u.PlayError, 'libreria'):
            self.upload()

    def test_drafts(self):
        old = {'name': '0.5.4', 'versionCodes': ['37'], 'status': 'draft'}
        self.assertEqual(['0.5.4'], u.plan_releases([LIVE, old], 39, '0.5.6', [])[1])
        for other in ({'status': 'draft'}, {'status': 'draft', 'versionCodes': ['40']},
                      {'status': 'completed', 'versionCodes': ['39']}):
            with self.assertRaises(u.PlayError):
                u.plan_releases([LIVE, other], 39, '0.5.6', [])

    def test_check_changes_nothing(self):
        self.assertIn('0.5.5 (38): completed', u.check(self.play()))
        self.assertEqual({'POST', 'GET', 'DELETE'}, {m for m, _ in self.server.calls})
        self.assertFalse(self.did('POST', ':commit'))
        self.server.denied = True
        with self.assertRaisesRegex(u.PlayError, 'invito e permessi'):
            u.check(self.play())

    def test_notes(self):
        self.assertEqual('• Ciao', u.parse_notes(NOTES)[0]['text'])
        for bad in ('', NOTES.replace('en-US', 'en-GB'), NOTES.replace('Ciao', 'x' * 500)):
            with self.assertRaises(u.PlayError):
                u.parse_notes(bad)
        folder = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../play/release-notes')
        newest = max(glob.glob(folder + '/*.txt'), key=lambda p: [int(n) for n in os.path.basename(p)[:-4].split('.')])
        with open(newest, encoding='utf-8') as f:
            u.parse_notes(f.read())

    def test_bad_key_is_never_printed(self):
        for secret in ('{"private_key": "SEGRETO"', '{"client_email": "a", "private_key": "SEGRETO"}', ''):
            out = io.StringIO()
            with mock.patch.dict(os.environ, {'PLAY_SERVICE_ACCOUNT_JSON': secret}), contextlib.redirect_stdout(out):
                self.assertEqual(1, u.main(['--check']))
            self.assertNotIn('SEGRETO', out.getvalue())


if __name__ == '__main__':
    unittest.main()
