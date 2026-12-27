"""Writes update.json (version, file, url, sha256) for the newest jar in build/libs. Used by the build workflow."""
import glob, hashlib, json, os, re, sys
repo = os.environ.get('GITHUB_REPOSITORY', 'sharkfin13/arcane-additions')
jar = sorted(glob.glob('build/libs/*.jar'))[-1]
name = os.path.basename(jar)
version = re.search(r'(\d+\.\d+\.\d+)', name).group(1)
sha = hashlib.sha256(open(jar, 'rb').read()).hexdigest()
json.dump({'version': version, 'file': name, 'url': f'https://github.com/{repo}/releases/download/private-latest/{name}', 'sha256': sha},
          open('update.json', 'w'), indent=2)
print(name, version, sha)
