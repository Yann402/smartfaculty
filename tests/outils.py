"""Outils communs aux scénarios : connexion OIDC, appels HTTP, pilotage de Docker Compose."""
import base64, hashlib, html, http.cookiejar, json, pathlib, re, secrets, subprocess, sys, time
import urllib.error, urllib.parse, urllib.request

RACINE = pathlib.Path(__file__).resolve().parent.parent
API, OIDC, RETOUR = "http://localhost:8080", "http://localhost:9000", "http://localhost:3000/connexion/retour"
ENV = dict(l.strip().split("=", 1) for l in (RACINE / ".env").read_text(encoding="utf-8").splitlines()
           if "=" in l and not l.lstrip().startswith("#"))
FST, FEG = "10000000-0000-4000-8000-000000000001", "10000000-0000-4000-8000-000000000002"
DL, FINANCE = "50000000-0000-4000-8000-000000000001", "50000000-0000-4000-8000-000000000004"
ALAOUI, BENNANI = "80000000-0000-4000-8000-000000000001", "80000000-0000-4000-8000-000000000002"
echecs = 0


def verifier(libelle, obtenu, attendu):
    global echecs
    ok = obtenu == attendu
    echecs += not ok
    print(("OK   " if ok else "ECHEC"), libelle, "->", obtenu, "" if ok else f"(attendu {attendu})")


class SansSuivre(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a):
        return None


def jeton(utilisateur, mot_de_passe):
    """Authorization Code + PKCE, comme le fera le navigateur."""
    web = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()), SansSuivre)

    def ouvrir(url, donnees=None):
        try:
            return web.open(urllib.request.Request(url, urllib.parse.urlencode(donnees).encode() if donnees else None))
        except urllib.error.HTTPError as e:
            return e
    page = ouvrir(OIDC + "/login").read().decode()
    csrf = html.unescape(re.search(r'name="_csrf"[^>]*value="([^"]+)"', page).group(1))
    ouvrir(OIDC + "/login", {"username": utilisateur, "password": mot_de_passe, "_csrf": csrf})
    verificateur = secrets.token_urlsafe(48)
    defi = base64.urlsafe_b64encode(hashlib.sha256(verificateur.encode()).digest()).rstrip(b"=").decode()
    r = ouvrir(OIDC + "/oauth2/authorize?" + urllib.parse.urlencode(dict(
        response_type="code", client_id="smartfaculty-web", scope="openid", redirect_uri=RETOUR,
        code_challenge=defi, code_challenge_method="S256")))
    code = urllib.parse.parse_qs(urllib.parse.urlparse(r.headers["Location"]).query)["code"][0]
    r = ouvrir(OIDC + "/oauth2/token", dict(grant_type="authorization_code", code=code, redirect_uri=RETOUR,
                                            client_id="smartfaculty-web", code_verifier=verificateur))
    return json.load(r)["access_token"]


def appeler(methode, chemin, jeton=None, corps=None):
    entetes = {"Content-Type": "application/json"}
    if jeton:
        entetes["Authorization"] = "Bearer " + jeton
    req = urllib.request.Request(API + chemin, json.dumps(corps).encode() if corps else None, entetes, method=methode)
    try:
        r = urllib.request.urlopen(req, timeout=30)
    except urllib.error.HTTPError as e:
        r = e
    texte = r.read().decode()
    return r.status, (json.loads(texte) if texte else {}), r.headers


FICHIERS = ["-f", "compose.yaml"]


def compose(*args):
    subprocess.run(["docker", "compose", *FICHIERS, *args], cwd=RACINE, check=True, capture_output=True)


def affectation(module, professeur, type_, groupe):
    return dict(moduleId=module, professeurId=professeur, anneeUniversitaire="2026-2027", type=type_, groupe=groupe,
                volumeHoraire=10)


def attendre(condition, delai=60, pas=0.05):
    """Renvoie la durée d'attente en ms, ou None si le délai est dépassé."""
    debut = time.time()
    while time.time() - debut < delai:
        if condition():
            return round((time.time() - debut) * 1000)
        time.sleep(pas)
    return None


def bilan():
    print("\nRésultat :", "tout est conforme" if echecs == 0 else f"{echecs} échec(s)")
    sys.exit(echecs != 0)
