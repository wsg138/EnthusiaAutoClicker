"""Exact compatibility release builder. Uses official installed loader APIs as javac dependencies; never packages Minecraft or loader classes. See docs/compatibility-builds.md."""
from pathlib import Path
import argparse,json,subprocess,zipfile,shutil,sys,re,os
root=Path(__file__).resolve().parent.parent
parser=argparse.ArgumentParser(description="Build exact Forge and NeoForge compatibility JARs against official installed loader APIs.")
parser.add_argument("--runtime-dir", type=Path, required=True, help="Isolated prepared installations: <mc>-Forge, <mc>-NeoForge, <mc>-Fabric, each containing libraries/")
parser.add_argument("--game-cache", type=Path, default=Path.home()/".gradle/caches/fabric-loom")
parser.add_argument("--output-dir", type=Path, default=root/"compat-jars")
parser.add_argument("--java21", type=Path, required=True, help="JDK 21 javac executable")
parser.add_argument("--java25", type=Path, required=True, help="JDK 25 javac executable")
parser.add_argument("targets", nargs="+", help="Exact targets such as 1.21.6-Forge or 26.1.1-NeoForge, or all")
options=parser.parse_args()
lab=options.runtime_dir.resolve();loom=options.game_cache.resolve()
cases=json.loads((root/"tools/compat-targets.json").read_text())
options.output_dir.mkdir(parents=True,exist_ok=True)
def build(mc,loader):
 d=lab/(mc+'-'+loader);ld=loader.lower();version=next(c for c in cases if c[0]==mc)
 forge,neo=version[-2:];target=forge if loader=='Forge' else neo
 modern=mc.startswith('26.')
 if modern:
  source=root/'versions/26.x';common=root/'common';shared=source/'shared-client'
 else:
  source=root/'versions'/mc;common=source/'common';shared=source/'shared-client'
 files=list((source/ld/'src/main/java').rglob('*.java'))+list((common/'src/main/java').rglob('*.java'))+list((shared/'src/main/java').rglob('*.java'))
 libs=list((d/'libraries').rglob('*.jar'))
 # Forge and NeoForge patched client is preferred over unpatched vanilla classes.
 prefix='forge-'+target if loader=='Forge' else 'neoforge-'+target
 patched=[p for p in libs if p.name==prefix+'-client.jar' or ('minecraft-client-patched' in p.name and target in p.name)]
 assert patched,(mc,loader,'no patched runtime jar')
 extra=list((lab/(mc+'-Fabric')/'libraries').rglob('*.jar'))
 if modern and not extra:extra=list((lab/'26.1-Fabric/libraries').rglob('*.jar'))
 cp=patched+[p for p in libs if p not in patched and not any(k in p.name for k in ['-slim.jar','-official.jar','-sources.jar','-extra.jar','-javadoc.jar','-natives-'])]+[p for p in extra if not any(k in p.name for k in ['-sources.jar','-natives-','-javadoc.jar'])]
 # NeoForge patched delta jars before the full mapped client jar, no unpatched obfuscated classes.
 cp=list(dict.fromkeys(cp))
 classes=d/'direct-classes'
 if classes.exists():shutil.rmtree(classes)
 classes.mkdir()
 java=str(options.java25 if modern else options.java21)
 args=['--release','25' if modern else '21','-proc:none','-encoding','UTF-8','-cp',';'.join(str(p.resolve()) for p in cp),'-d',str(classes.resolve())]+[str(p.resolve()) for p in files]
 arg=d/'direct-compile.args';arg.write_text('\n'.join('"'+x.replace('\\','/')+'"' for x in args))
 with (d/'direct-compile.log').open('w') as log:
  result=subprocess.run([java,'@'+str(arg)],stdout=log,stderr=subprocess.STDOUT,timeout=90)
 if result.returncode:return False
 resources=source/ld/'src/main/resources';entries={p.relative_to(resources).as_posix():p.read_bytes() for p in resources.rglob('*') if p.is_file()}
 if modern:
  assets=root/'versions/1.21.x/fabric/src/main/resources/assets/enthusia_autoclicker'
  entries['assets/enthusia_autoclicker/lang/en_us.json']=(assets/'lang/en_us.json').read_bytes()
  entries['enthusia_autoclicker.png']=(assets/'icon.png').read_bytes()
 key='META-INF/mods.toml' if loader=='Forge' else 'META-INF/neoforge.mods.toml'
 meta=entries[key].decode().replace('$'+'{version}','1.3.5').replace('$'+'{minecraft_version_label}',mc).replace('$'+'{minecraft_version_range}','['+mc+']').replace('$'+'{neoforge_version}',neo or '').replace('$'+'{forge_version}',forge or '')
 if loader=='Forge':
  major=forge.split('-')[1].split('.')[0]
  meta=re.sub(r'loaderVersion="\[[^"]+"','loaderVersion="['+major+',)"',meta)
  meta=re.sub(r'(modId="forge"\n(?:mandatory=true|type="required")\nversionRange=")[^"]+"',lambda m:m.group(1)+'['+forge.split('-')[1]+',)"',meta)
 assert '$'+'{' not in meta,meta
 entries[key]=meta.encode()
 with zipfile.ZipFile(loom/mc/'minecraft-client.jar') as z:pack=json.loads(z.read('version.json'))['pack_version']
 p={'description':'Enthusia AutoClicker resources'}
 if 'resource' in pack:p['pack_format']=pack['resource']
 else:p.update({'min_format':[pack['resource_major'],pack['resource_minor']],'max_format':[pack['resource_major'],pack['resource_minor']]})
 entries['pack.mcmeta']=json.dumps({'pack':p}).encode()
 # Include only project classes and resources.
 for f in classes.rglob('*.class'):entries[f.relative_to(classes).as_posix()]=f.read_bytes()
 entries['META-INF/MANIFEST.MF']=b'Manifest-Version: 1.0\r\n\r\n'
 out=options.output_dir/f'EnthusiaAutoClicker-{mc}-{loader}.jar'
 with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
  for k,v in sorted(entries.items()):z.writestr(zipfile.ZipInfo(k),v,compress_type=zipfile.ZIP_DEFLATED)
 with zipfile.ZipFile(out) as z:assert z.testzip() is None and 'net/enthusia/autoclicker/client/AutoclickerRuntime.class' in z.namelist()
 print(mc,loader,'BUILT',out.name,flush=True)
 return True
if __name__=='__main__':
 targets=options.targets if options.targets!=['all'] else [c[0]+'-'+loader for c in cases for loader,ver in [('Forge',c[-2]),('NeoForge',c[-1])] if ver]
 failed=[]
 for arg in targets:
  mc,loader=arg.rsplit('-',1)
  try:
   if loader not in ['Forge','NeoForge'] or not build(mc,loader):failed.append(arg)
  except Exception as e:failed.append(arg);print(arg,'ERROR',repr(e),flush=True)
 if failed:raise SystemExit('Failed targets: '+', '.join(failed))
