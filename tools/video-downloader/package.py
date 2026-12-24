import pathlib, zipfile, subprocess, os, shutil, hashlib, time
home=pathlib.Path.home()
build=home/"workspace/video-downloader-patches/build"; classes=build/"classes"
out_dir=home/"workspace/your_files/video-downloader-patches"; out_dir.mkdir(parents=True,exist_ok=True)
out=out_dir/"Zahid-Video-Downloader-Patches-1.1.0.mpp"
kt=sorted(str(p.relative_to(classes))[:-6].replace("/",".") for p in classes.rglob("*Kt.class") if "$" not in p.name)
manifest=("Manifest-Version: 1.0\n"
"Name: Zahid Video Downloader Patches\n"
"Description: Video Downloader 2.8.0 patches derived from BlazeFTL\n FTL-Patches and Wagg13Patch_Morphe (GPL-3.0). Credit: both.\n"
"Version: 1.1.0\n"
f"Timestamp: {int(time.time()*1000)}\n"
"Source: https://codeberg.org/BlazeFTL/FTL-Patches\n"
"Author: Zahid (derived from BlazeFTL, Wagg13)\n"
"License: GPL-3.0\n"
"Patcher-Version: 2.9.1\n")
assert max(len(l.encode()) for l in manifest.splitlines())<=72
dexdir=build/"dex"; shutil.rmtree(dexdir,ignore_errors=True); dexdir.mkdir()
jar_tmp=build/"classes.jar"
with zipfile.ZipFile(jar_tmp,"w",zipfile.ZIP_DEFLATED) as z:
    for p in sorted(classes.rglob("*.class")): z.write(p,p.relative_to(classes))
tc=home/"workspace/brave-1.102.72-patches/toolchain"
env=dict(os.environ,JAVA_HOME=str(tc/"jdk-21.0.13.1+2"),PATH=str(tc/"jdk-21.0.13.1+2/bin")+":"+os.environ["PATH"])
r=subprocess.run([str(tc/"android-sdk/build-tools/35.0.0/d8"),"--min-api","26","--output",str(dexdir),str(jar_tmp)],capture_output=True,text=True,env=env)
print("d8",r.returncode,r.stderr[-500:]); assert r.returncode==0
with zipfile.ZipFile(build/"blaze-1.43.7.6.mpp") as sz:
    ext_vd=sz.read("extensions/videodownloader.mpe")
    ext_sig=sz.read("extensions/signature.mpe")
print("videodownloader.mpe",len(ext_vd),hashlib.sha256(ext_vd).hexdigest())
print("signature.mpe",len(ext_sig),hashlib.sha256(ext_sig).hexdigest())
with zipfile.ZipFile(out,"w",zipfile.ZIP_DEFLATED) as z:
    z.writestr("META-INF/MANIFEST.MF",manifest)
    z.writestr("META-INF/morphe/patch-classes","version=1\nmax-class-file-version=55\n"+"\n".join(kt)+"\n")
    for p in sorted(classes.rglob("*.class")): z.write(p,p.relative_to(classes))
    for p in sorted(classes.rglob("*.kotlin_module")): z.write(p,p.relative_to(classes))
    z.writestr("extensions/videodownloader.mpe",ext_vd)
    z.writestr("extensions/signature.mpe",ext_sig)
    for d in sorted(dexdir.glob("classes*.dex")): z.write(d,d.name)
print(out,out.stat().st_size,"sha256",hashlib.sha256(out.read_bytes()).hexdigest())
print("patch Kt",kt)
