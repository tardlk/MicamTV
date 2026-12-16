package main
import (
"github.com/AlexxIT/go2rtc/internal/app"
"github.com/AlexxIT/go2rtc/internal/streams"
"github.com/AlexxIT/go2rtc/internal/rtsp"
"github.com/AlexxIT/go2rtc/internal/xiaomi"
"os"
"bufio"
"fmt"
"net/http"
"net/http/httptest"
"strings"
"encoding/json"
"crypto/rand"
)
type Request struct { Op,Data string }
func invoke(q Request) (int,string){
 method,path,body:="GET","/api/xiaomi",""
 switch q.Op {
 case "login": method,body="POST",q.Data
 case "list": path+="?region=cn&id="+q.Data
 case "accounts":
 case "play":
  if !strings.HasPrefix(q.Data,"xiaomi://"){return 400,"invalid"}
  name:=rand.Text()
  if _,err:=streams.New(name,q.Data);err!=nil{return 400,"invalid"}
  return 200,"rtsp://127.0.0.1:"+rtsp.Port+"/"+name
 default:return 400,"invalid"
 }
 r:=httptest.NewRequest(method,path,strings.NewReader(body))
 r.Header.Set("Content-Type","application/x-www-form-urlencoded")
 w:=httptest.NewRecorder()
 http.DefaultServeMux.ServeHTTP(w,r)
 return w.Code,w.Body.String()
}
func main(){
 os.Args=[]string{"micam","-config","session.yaml","-config",`{"rtsp":{"listen":"127.0.0.1:0"},"log":{"level":"error"}}`}
 app.Version="1.10.0"
 app.Init()
 streams.Init()
 rtsp.Init()
 if rtsp.Port==""||rtsp.Port=="0"{os.Exit(1)}
 xiaomi.Init()
 scanner:=bufio.NewScanner(os.Stdin)
 for scanner.Scan(){
  var q Request
  if json.Unmarshal(scanner.Bytes(),&q)!=nil{break}
  code,data:=invoke(q)
  result,_:=json.Marshal(map[string]any{"code":code,"data":data})
  fmt.Println("TVRESULT"+string(result))
 }
}
