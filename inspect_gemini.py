from pathlib import Path
import zipfile

path = Path.home() / '.m2' / 'repository' / 'dev' / 'langchain4j' / 'langchain4j-google-ai-gemini' / '1.0.0-beta1' / 'langchain4j-google-ai-gemini-1.0.0-beta1.jar'
if not path.exists():
    raise FileNotFoundError(path)

with zipfile.ZipFile(path, 'r') as z:
    names = [n for n in z.namelist() if n.endswith('.class') and 'Gemini' in n]
    print('Found', len(names), 'Gemini-related class files')
    for name in names:
        data = z.read(name)
        text = ''.join(chr(b) if 32 <= b <= 126 else '\n' for b in data)
        if any(k in text.lower() for k in ['endpoint', 'api', 'google', 'gemini']):
            print('---', name)
            for line in text.split('\n'):
                if any(k in line.lower() for k in ['endpoint', 'api', 'google', 'gemini']):
                    print(line)
