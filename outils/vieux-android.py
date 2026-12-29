"""Cherche dans l'APK les fonctions que les vieux Android n'ont pas : le jeu se fermerait en les appelant.
   Après une construction : python outils/vieux-android.py
   Les lignes « android/ » sont normales si le code vérifie Build.VERSION.SDK_INT avant."""
import glob, os, re, subprocess, tempfile, zipfile
import xml.etree.ElementTree as ET

MIN = 29                                    # le minSdk du jeu
CONNUES = {'java/lang/StringBuilder.getChars'}  # déjà là avant, dans sa classe mère
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
sdk = os.path.join(os.environ['LOCALAPPDATA'], 'Android', 'Sdk')
dexdump = sorted(glob.glob(sdk + '/build-tools/*/dexdump.exe'))[-1]
versions = sorted(glob.glob(sdk + '/platforms/*/data/api-versions.xml'))[-1]
apk = max(glob.glob('app/build/outputs/apk/*/*.apk'), key=os.path.getmtime)

classes = {}
for c in ET.parse(versions).getroot().iter('class'):
    n = int(c.get('since', '1').split('.')[0])
    membres = {x.get('name'): max(n, int(x.get('since', str(n)).split('.')[0])) for x in c if x.tag in ('method', 'field')}
    classes[c.get('name')] = n, membres, [x.get('name') for x in c if x.tag in ('extends', 'implements')]

def depuis(classe, membre):
    """La version d'Android où ce membre est arrivé, dans cette classe ou celles d'au-dessus."""
    if classe not in classes: return 0
    n, membres, dessus = classes[classe]
    return membres.get(membre) or min((v for v in (depuis(d, membre) for d in dessus) if v), default=0)

trouvees = set()
with tempfile.TemporaryDirectory() as d, zipfile.ZipFile(apk) as z:
    for f in z.namelist():
        if not f.endswith('.dex'): continue
        code = subprocess.run([dexdump, '-d', z.extract(f, d)], capture_output=True, text=True, encoding='utf8', errors='replace').stdout
        trouvees |= set(re.findall(r'(?:invoke|sget|iget)\S* .*?L((?:java|android)/[^ ;]+);\.([^ :]+):(\S+)', code))
for classe, nom, forme in sorted(trouvees):
    v = depuis(classe, nom + forme if forme.startswith('(') else nom) or classes.get(classe, (0,))[0]
    if v > MIN and classe + '.' + nom not in CONNUES: print(f'Android {v} : {classe}.{nom}{forme}')
print(len(trouvees), 'fonctions regardées dans', apk)
