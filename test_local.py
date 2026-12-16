from pathlib import Path
import json, subprocess as sp,tempfile,re
ff=str(next(Path("build/test").resolve().glob("*/binaries/ffmpeg-*")))
with tempfile.TemporaryDirectory() as d:
 Path(d,"session.yaml").write_text("streams:\n  demo: []\n")
 p=sp.Popen([str(Path("build/testhost").resolve())],cwd=d,stdin=sp.PIPE,stdout=sp.PIPE,text=True)
 try:
  def call(op,data=""):
   p.stdin.write(json.dumps(dict(Op=op,Data=data))+"\n");p.stdin.flush()
   line=p.stdout.readline();print(line[:130]);return json.loads(line[8:])
  assert json.loads(call("accounts")["data"])==[]
  assert call("play","http://invalid")["code"]==400
  url=call("play","xiaomi://123:cn@192.168.0.7?did=1&model=chuangmi.camera.029a02")["data"].rsplit("/",1)[0]+"/demo"
  pub=sp.Popen([ff,"-loglevel","error","-re","-f","lavfi","-i","testsrc2=size=320x180:rate=15","-c:v","libx264","-preset","ultrafast","-g","15","-rtsp_transport","tcp","-f","rtsp",url])
  try:
   import time;time.sleep(1.2)
   r=sp.run([ff,"-loglevel","error","-rtsp_transport","tcp","-i",url,"-frames:v","3","-f","rawvideo","-"],stdout=sp.PIPE,timeout=10)
   print("decoded",len(r.stdout));assert len(r.stdout)==259200
  finally:pub.terminate();pub.wait()
 finally:p.stdin.close();p.wait()
