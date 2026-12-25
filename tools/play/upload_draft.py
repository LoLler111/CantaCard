#!/usr/bin/env python3
"""Carica un AAB su Google Play come BOZZA nel canale di produzione (Google Play Developer API v3).

Non pubblica mai niente: lo stato della release è sempre "draft", l'ultimo passo si fa a mano nella
Play Console. Lo usano i workflow release.yml e play-check.yml; guida in play/README.md.

  upload_draft.py --check                          prova l'accesso, senza cambiare niente
  upload_draft.py --notes FILE                     controlla solo il testo delle novità
  upload_draft.py --aab FILE --notes FILE --version-code N --version-name X

La chiave JSON dell'account di servizio si legge dalla variabile PLAY_SERVICE_ACCOUNT_JSON e non si
stampa mai. Solo libreria standard, più `openssl` per firmare la richiesta di accesso.
"""
import argparse
import base64
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request

PACKAGE = 'io.github.loller111.cantacard'
TRACK = 'production'
API = 'https://androidpublisher.googleapis.com'
TOKEN_URL = 'https://oauth2.googleapis.com/token'
SCOPE = 'https://www.googleapis.com/auth/androidpublisher'
LANGUAGES = ('it-IT', 'en-US')
MAX_NOTES = 500  # limite del Play per lingua


class PlayError(Exception):
    """Errore da mostrare all'utente, senza traccia."""


def parse_notes(text):
    """Il file play/release-notes/<versione>.txt: un blocco <lingua>...</lingua> per lingua."""
    notes = []
    for lang in LANGUAGES:
        found = re.findall(rf'<{lang}>\s*(.*?)\s*</{lang}>', text, re.S)
        if len(found) != 1 or not found[0]:
            raise PlayError(f'Novità: serve un blocco <{lang}>…</{lang}> non vuoto')
        if len(found[0]) > MAX_NOTES:
            raise PlayError(f'Novità {lang}: {len(found[0])} caratteri, il massimo è {MAX_NOTES}')
        notes.append({'language': lang, 'text': found[0]})
    return notes


def plan_releases(current, version_code, version_name, notes):
    """Le release del canale con la bozza in più: quelle già pubblicate restano come sono.

    Una bozza di una versione precedente viene sostituita (il Play ne tiene una sola); una bozza
    vuota o più recente no: l'ha fatta qualcuno nella Console.
    """
    kept, replaced = [], []
    for release in current:
        codes = [int(c) for c in release.get('versionCodes', [])]
        label = release.get('name') or ', '.join(map(str, codes)) or 'senza nome'
        if release.get('status') != 'draft':
            if codes and max(codes) >= version_code:
                raise PlayError(f'Nel canale c\'è già la release {label}, uguale o più recente: alzare versionCode')
            kept.append(release)
        elif not codes or max(codes) > version_code:
            raise PlayError(f'Nella Console c\'è già una bozza ({label}) non creata da questa versione: '
                            'pubblicarla o eliminarla, poi rilanciare')
        else:
            replaced.append(label)
    draft = {
        'name': version_name,
        'versionCodes': [str(version_code)],
        'status': 'draft',
        'releaseNotes': notes,
    }
    return kept + [draft], replaced


def summary_of(releases):
    """Quello che deve restare identico delle release già pubblicate."""
    return sorted((r.get('status'), tuple(sorted(map(str, r.get('versionCodes', [])))), r.get('userFraction'))
                  for r in releases if r.get('status') != 'draft')


def b64url(data):
    return base64.urlsafe_b64encode(data).rstrip(b'=')


def load_account(text):
    if not text.strip():
        raise PlayError('Manca il segreto PLAY_SERVICE_ACCOUNT_JSON (guida in play/README.md)')
    try:
        account = json.loads(text)
        email, key = account['client_email'], account['private_key']
    except (ValueError, KeyError, TypeError):
        # Senza dettagli: il messaggio potrebbe contenere pezzi della chiave.
        raise PlayError('PLAY_SERVICE_ACCOUNT_JSON non è la chiave JSON di un account di servizio: '
                        'incollare tutto il contenuto del file') from None
    return email, key


def sign_jwt(email, key, now, audience):
    head = b64url(json.dumps({'alg': 'RS256', 'typ': 'JWT'}).encode())
    claims = b64url(json.dumps({'iss': email, 'scope': SCOPE, 'aud': audience, 'iat': now, 'exp': now + 3600}).encode())
    body = head + b'.' + claims
    # La chiave passa dallo standard input: non finisce mai su disco né tra gli argomenti.
    with tempfile.NamedTemporaryFile() as data:
        data.write(body)
        data.flush()
        done = subprocess.run(['openssl', 'dgst', '-sha256', '-sign', '/dev/stdin', data.name],
                              input=key.encode(), capture_output=True)
    if done.returncode != 0:
        raise PlayError('La chiave privata nel JSON non è leggibile: scaricarne una nuova da Google Cloud')
    return (body + b'.' + b64url(done.stdout)).decode()


def explain(status, message):
    hint = ''
    low = message.lower()
    if 'has not been used in project' in low or 'is disabled' in low:
        hint = 'Attivare la "Google Play Android Developer API" nel progetto Google Cloud (passo 1).'
    elif 'review' in low:
        hint = ('Se c\'è una revisione in corso, aspettare che finisca e rilanciare solo questo job '
                '("Re-run failed jobs").')
    elif status in (401, 403):
        hint = ('Controllare invito e permessi dell\'account di servizio nella Play Console (passo 3); '
                'appena invitato possono servire alcune ore.')
    elif status == 404:
        hint = 'L\'account di servizio non vede CantaCard: controllare l\'invito nella Play Console (passo 3).'
    return f'Google Play ha risposto {status}: {message}' + (f'\n{hint}' if hint else '')


class Play:
    def __init__(self, email, key, api=API, token_url=TOKEN_URL):
        self.root = f'androidpublisher/v3/applications/{PACKAGE}/edits'
        self.api = api
        self.token = None
        form = urllib.parse.urlencode({
            'grant_type': 'urn:ietf:params:oauth:grant-type:jwt-bearer',
            'assertion': sign_jwt(email, key, int(time.time()), token_url),
        }).encode()
        self.token = self._send('POST', token_url, form, 'application/x-www-form-urlencoded')['access_token']

    def _send(self, method, url, data=None, content_type='application/json', timeout=60):
        request = urllib.request.Request(url, data=data, method=method)
        if data is not None:
            request.add_header('Content-Type', content_type)
        if self.token:
            request.add_header('Authorization', f'Bearer {self.token}')
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                body = response.read()
        except urllib.error.HTTPError as e:
            body = e.read().decode('utf-8', 'replace')
            try:
                parsed = json.loads(body)
                error = parsed.get('error')
                message = error['message'] if isinstance(error, dict) else parsed.get('error_description') or str(error)
            except (ValueError, KeyError, AttributeError):
                message = body[:300]
            raise PlayError(explain(e.code, message)) from None
        except (urllib.error.URLError, TimeoutError) as e:
            raise PlayError(f'Google Play non risponde: {e}') from None
        return json.loads(body) if body.strip() else {}

    def call(self, method, path='', body=None):
        data = None if body is None else json.dumps(body).encode()
        if method == 'POST' and data is None:
            data = b''
        return self._send(method, f'{self.api}/{self.root}{path}', data)

    def open(self):
        return self.call('POST', '', {})['id']

    def discard(self, edit):
        try:
            self.call('DELETE', f'/{edit}')
        except PlayError:
            pass  # Una modifica non confermata scade da sola e non ha effetti.

    def releases(self, edit):
        return self.call('GET', f'/{edit}/tracks/{TRACK}').get('releases', [])

    def upload(self, edit, aab):
        return self._send('POST', f'{self.api}/upload/{self.root}/{edit}/bundles?uploadType=media', aab,
                          'application/octet-stream', timeout=600)


def check(play):
    edit = play.open()
    try:
        releases = play.releases(edit)
    finally:
        play.discard(edit)
    lines = [f'- {r.get("name", "?")} ({", ".join(r.get("versionCodes", [])) or "vuota"}): {r.get("status")}'
             for r in releases]
    return 'Accesso a Google Play riuscito, niente è stato cambiato. Canale di produzione:\n' + \
        ('\n'.join(lines) or '- nessuna release')


def upload_draft(play, aab, version_code, version_name, notes):
    edit = play.open()
    try:
        before = play.releases(edit)
        releases, replaced = plan_releases(before, version_code, version_name, notes)
        sha = hashlib.sha256(aab).hexdigest()
        known = {b['versionCode']: b.get('sha256') for b in play.call('GET', f'/{edit}/bundles').get('bundles', [])}
        if version_code in known:
            if known[version_code] != sha:
                raise PlayError(f'Il versionCode {version_code} è già sul Play con un altro file: creare la release '
                                'nella Console con "Aggiungi dalla libreria", oppure alzare versionCode')
        else:
            uploaded = play.upload(edit, aab)
            if uploaded.get('versionCode') != version_code or uploaded.get('sha256', sha) != sha:
                raise PlayError(f'Il Play ha letto un file diverso da quello atteso ({uploaded.get("versionCode")})')
        play.call('PUT', f'/{edit}/tracks/{TRACK}', {'track': TRACK, 'releases': releases})
        after = play.releases(edit)
        # Prima di confermare: le release già pubblicate non devono cambiare e la nuova è una bozza.
        if summary_of(after) != summary_of(before):
            raise PlayError('Il canale di produzione cambierebbe anche per gli utenti: annullato, niente è stato modificato')
        if not any(r.get('status') == 'draft' and str(version_code) in map(str, r.get('versionCodes', [])) for r in after):
            raise PlayError('La bozza non risulta nel canale: annullato, niente è stato modificato')
        # Senza questo parametro Google annullerebbe una revisione in corso per rifarla.
        play.call('POST', f'/{edit}:commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW')
    except BaseException:
        play.discard(edit)
        raise
    text = (f'Bozza {version_name} ({version_code}) caricata su Google Play, canale di produzione. **Non è pubblicata**: '
            'nella Play Console aprire Produzione, controllare la bozza e inviarla.')
    if replaced:
        text += f'\nHa sostituito la bozza precedente: {", ".join(replaced)}.'
    return text


def main(argv=None):
    parser = argparse.ArgumentParser(description='Bozza su Google Play')
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--aab')
    parser.add_argument('--notes')
    parser.add_argument('--version-code', type=int)
    parser.add_argument('--version-name')
    args = parser.parse_args(argv)
    if args.aab and not (args.notes and args.version_code and args.version_name):
        parser.error('--aab vuole anche --notes, --version-code e --version-name')
    if not (args.check or args.aab or args.notes):
        parser.error('serve --check, --notes o --aab')
    try:
        notes = None
        if args.notes:
            try:
                with open(args.notes, encoding='utf-8') as f:
                    notes = parse_notes(f.read())
            except FileNotFoundError:
                raise PlayError(f'Mancano le novità per il Play: {args.notes}') from None
            text = f'Novità per il Play valide: {args.notes}'
        if args.check or args.aab:
            play = Play(*load_account(os.environ.get('PLAY_SERVICE_ACCOUNT_JSON', '')))
            if args.check:
                text = check(play)
            if args.aab:
                with open(args.aab, 'rb') as f:
                    text = upload_draft(play, f.read(), args.version_code, args.version_name, notes)
    except PlayError as e:
        # Su GitHub Actions compare in cima alla pagina del run (gli a capo vanno scritti %0A).
        message = str(e)
        print('::error::' + message.replace('%', '%25').replace('\r', '').replace('\n', '%0A')
              if os.environ.get('GITHUB_ACTIONS') else f'Errore: {message}')
        return 1
    print(text)
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a', encoding='utf-8') as f:
            f.write(text + '\n')
    return 0


if __name__ == '__main__':
    sys.exit(main())
