package id.museku.pro;

/** Skrip injeksi WebView — ditulis sendiri untuk MuseKu Pro. */
public final class Js {
    private Js() {}

    public static final String BLOB_HOOK =
        "(function(){if(window.__musekuBlobHook)return;window.__musekuBlobHook=true;" +
        "window.__musekuBlobs={};var orig=URL.createObjectURL.bind(URL);" +
        "URL.createObjectURL=function(o){var u=orig(o);try{if(o instanceof Blob)window.__musekuBlobs[u]=o;}catch(e){}return u;};})()";

    public static String blobDownload(String id, String url, String filename) {
        return "(function(){var id=" + quote(id) + ";function fail(m){try{MusekuBlob.onError(id,m);}catch(e){}}" +
        "function stream(blob){var total=blob.size;if(!MusekuBlob.onBegin(id,total," + quote(filename) + "))return;" +
        "var pos=0;function next(){if(pos>=total){MusekuBlob.onFinish(id);return;}" +
        "var slice=blob.slice(pos,Math.min(pos+262144,total));var r=new FileReader();" +
        "r.onloadend=function(){var s=r.result||'';var i=s.indexOf(',');" +
        "if(!MusekuBlob.onChunk(id,i>=0?s.substring(i+1):s))return;pos+=slice.size;next();};" +
        "r.onerror=function(){fail('reader error');};r.readAsDataURL(slice);}next();}" +
        "var held=(window.__musekuBlobs||{})[" + quote(url) + "];if(held){stream(held);return;}" +
        "var x=new XMLHttpRequest();x.open('GET'," + quote(url) + ",true);x.responseType='blob';" +
        "x.onload=function(){if(x.status===200||x.status===0)stream(x.response);else fail('xhr '+x.status);};" +
        "x.onerror=function(){fail('xhr error');};x.send();})()";
    }

    public static final String AVATAR_PROBE =
        "(function(){var out={avatar:null,score:0};try{var imgs=document.querySelectorAll('img');" +
        "for(var i=0;i<imgs.length;i++){var im=imgs[i];var src=im.currentSrc||im.src||'';if(!src||src.indexOf('data:')===0)continue;" +
        "var r=im.getBoundingClientRect();if(r.width<16||r.height<16||r.width>110||r.height>110)continue;" +
        "var ratio=r.width/r.height;if(ratio<0.7||ratio>1.43)continue;" +
        "var hint=(src+' '+(im.alt||'')+' '+(typeof im.className==='string'?im.className:'')).toLowerCase();" +
        "if(hint.indexOf('logo')>=0||hint.indexOf('mascot')>=0||hint.indexOf('jolly')>=0)continue;" +
        "var sc=0;if(r.top<160&&r.left>window.innerWidth*0.5)sc+=10;" +
        "if(hint.indexOf('avatar')>=0)sc+=5;if(hint.indexOf('profile')>=0)sc+=4;" +
        "if(im.closest&&im.closest('button,a,header,nav'))sc+=2;" +
        "if(sc>out.score){out.score=sc;out.avatar=src;}}}catch(e){}" +
        "try{MusekuBridge.onAvatar(JSON.stringify(out));}catch(e){}})()";

    /** Signature daftar chat + status kerja, untuk notifikasi & monitor. */
    public static final String WATCH_PROBE =
        "(function(){var out={sig:'',login:false,working:false,conv:''};try{" +
        "var path=(location.pathname||'').toLowerCase();" +
        "if(path.indexOf('login')>=0||path.indexOf('signin')>=0||path.indexOf('/auth')>=0||document.querySelector('input[type=\"password\"]'))" +
        "{MusekuBridge.onWatch(JSON.stringify(out));return;}out.login=true;" +
        "function clean(s,n){return (s||'').replace(/\\s+/g,' ').trim().substring(0,n);}" +
        "var parts=[],seen={},first='';var links=document.querySelectorAll('a[href]');" +
        "for(var i=0;i<links.length&&parts.length<6;i++){var href=links[i].getAttribute('href')||'';" +
        "var m=href.match(/\\/(chat|c|conversation|conversations)\\/([A-Za-z0-9\\-_]+)/);if(!m||seen[m[2]])continue;" +
        "var txt=clean(links[i].innerText||links[i].textContent,120);if(!txt)continue;" +
        "seen[m[2]]=1;parts.push(m[2]+'='+txt.replace(/[0-9]/g,''));if(!first)first=txt;}" +
        "var btns=document.querySelectorAll('button,[role=\"button\"]');" +
        "for(var j=0;j<btns.length;j++){var lab=((btns[j].getAttribute('aria-label')||'')+' '+(btns[j].textContent||'')).toLowerCase();" +
        "if(lab.indexOf('stop')>=0||lab.indexOf('berhenti')>=0){out.working=true;break;}}" +
        "var unread='';var cand=document.querySelectorAll('[aria-label],[title]');" +
        "for(var k=0;k<cand.length;k++){var l=((cand[k].getAttribute('aria-label')||'')+' '+(cand[k].getAttribute('title')||'')).toLowerCase();" +
        "if(l.indexOf('unread')>=0||l.indexOf('belum dibaca')>=0){unread=clean(cand[k].getAttribute('aria-label'),40);break;}}" +
        "out.sig='T:'+(document.title||'')+'|U:'+unread+'|C:'+parts.join(';;');out.conv=clean(first,90);" +
        "}catch(e){}try{MusekuBridge.onWatch(JSON.stringify(out));}catch(e){}})()";

    private static final String BC_PRELUDE =
        "var BC={vis:function(el){if(!el)return false;var r=el.getBoundingClientRect();if(r.width<40||r.height<10)return false;" +
        "var st=getComputedStyle(el);return st.display!=='none'&&st.visibility!=='hidden';}," +
        "composer:function(){var sels=['textarea[data-testid*=\"composer\" i]','textarea[placeholder*=\"pesan\" i]'," +
        "'textarea[placeholder*=\"message\" i]','textarea[placeholder*=\"tulis\" i]','textarea[placeholder*=\"ask\" i]'," +
        "'[contenteditable=\"true\"][role=\"textbox\"]','[contenteditable=\"true\"][aria-label*=\"message\" i]'," +
        "'[contenteditable=\"true\"][aria-label*=\"pesan\" i]'];" +
        "for(var i=0;i<sels.length;i++){var els=document.querySelectorAll(sels[i]);" +
        "for(var j=0;j<els.length;j++)if(BC.vis(els[j]))return els[j];}" +
        "var tas=document.querySelectorAll('textarea,[contenteditable=\"true\"]'),best=null,bestY=-1;" +
        "for(var k=0;k<tas.length;k++){if(!BC.vis(tas[k]))continue;var y=tas[k].getBoundingClientRect().top;" +
        "if(y>bestY){bestY=y;best=tas[k];}}return best;}," +
        "isLogin:function(){var p=(location.pathname||'').toLowerCase();" +
        "if(p.indexOf('login')>=0||p.indexOf('signin')>=0||p.indexOf('/auth')>=0)return true;" +
        "if(document.querySelector('input[type=\"password\"]'))return true;" +
        "var nodes=document.querySelectorAll('a,button');" +
        "for(var i=0;i<nodes.length;i++){var t=(nodes[i].textContent||'').trim().toLowerCase();" +
        "if(t==='masuk'||t==='login'||t==='log in'||t==='sign in')return true;}return false;}," +
        "text:function(el){if(!el)return '';return el.value!==undefined&&el.value!==null?el.value:(el.textContent||'');}," +
        "norm:function(x){return (x||'').replace(/\\s+/g,' ').trim();}," +
        "report:function(o){try{MusekuJob.onEvent(JSON.stringify(o));}catch(e){}}};" ;

    public static final String BC_DETECT = BC_PRELUDE +
        "(function(){var o={step:'detect',state:'unknown',url:location.href};try{var c=BC.composer();" +
        "if(c&&!c.disabled&&!c.readOnly)o.state='composer';else if(BC.isLogin())o.state='login';" +
        "}catch(e){o.err=''+e;}BC.report(o);})()";

    public static String bcInsert(String text) {
        return BC_PRELUDE +
        "(function(){var o={step:'insert',ok:false};try{var el=BC.composer();if(!el){o.reason='nocomposer';BC.report(o);return;}" +
        "var text=" + quote(text) + ";el.focus();" +
        "if(el.tagName==='TEXTAREA'||el.tagName==='INPUT'){" +
        "var proto=el.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;" +
        "var desc=Object.getOwnPropertyDescriptor(proto,'value');" +
        "if(desc&&desc.set)desc.set.call(el,text);else el.value=text;" +
        "try{el.dispatchEvent(new InputEvent('input',{bubbles:true,inputType:'insertText',data:text}));}" +
        "catch(e){el.dispatchEvent(new Event('input',{bubbles:true}));}" +
        "el.dispatchEvent(new Event('change',{bubbles:true}));}" +
        "else{var done=false;try{var sel=getSelection();var range=document.createRange();" +
        "range.selectNodeContents(el);sel.removeAllRanges();sel.addRange(range);" +
        "done=document.execCommand('insertText',false,text);}catch(e){}" +
        "if(!done){el.textContent=text;el.dispatchEvent(new Event('input',{bubbles:true}));}}" +
        "o.ok=BC.norm(BC.text(el)).indexOf(BC.norm(text))>=0;if(!o.ok)o.reason='notapplied';" +
        "}catch(e){o.reason='error';o.err=''+e;}BC.report(o);})()";
    }

    public static String bcSend(String needle, boolean allowClick, boolean clickedBefore) {
        return BC_PRELUDE +
        "(function(){var o={step:'send',ok:false,clicked:false,via:null};try{" +
        "var allowClick=" + allowClick + ";var needle=" + quote(needle) + ";var clickedBefore=" + clickedBefore + ";" +
        "var comp=BC.composer();" +
        "if(clickedBefore&&(!comp||BC.norm(BC.text(comp)).indexOf(BC.norm(needle))<0)){o.ok=true;o.via='already';BC.report(o);return;}" +
        "function lab(b){return ((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')+' '+" +
        "(b.getAttribute('data-testid')||'')+' '+(b.textContent||'')).toLowerCase();}" +
        "var scopes=[];if(comp){var f=comp.closest('form');if(f)scopes.push(f);" +
        "var c=comp.parentElement;for(var i=0;i<5&&c;i++){scopes.push(c);c=c.parentElement;}}scopes.push(document);" +
        "var btn=null;for(var s=0;s<scopes.length&&!btn;s++){var btns=scopes[s].querySelectorAll('button,[role=\"button\"],input[type=\"submit\"]');" +
        "for(var j=0;j<btns.length;j++){var l=lab(btns[j]);" +
        "var labelled=l.indexOf('send')>=0||l.indexOf('kirim')>=0||btns[j].getAttribute('type')==='submit';" +
        "if(!labelled)continue;if(BC.vis(btns[j])&&!btns[j].disabled&&btns[j].getAttribute('aria-disabled')!=='true'){btn=btns[j];break;}}}" +
        "if(btn&&allowClick){btn.click();o.ok=true;o.clicked=true;o.via='button';BC.report(o);return;}" +
        "if(btn){o.reason='stillready';BC.report(o);return;}" +
        "if(comp&&allowClick){comp.focus();" +
        "['keydown','keypress','keyup'].forEach(function(t){comp.dispatchEvent(new KeyboardEvent(t," +
        "{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true,cancelable:true}));});" +
        "o.ok=true;o.clicked=true;o.via='enter';}" +
        "else o.reason=comp?'stillready':'nocomposer';" +
        "}catch(e){o.reason='error';o.err=''+e;}BC.report(o);})()";
    }

    public static String bcVerify(String needle, boolean clickedBefore) {
        return BC_PRELUDE +
        "(function(){var o={step:'verify',found:false,composerClear:false,isLogin:false,url:location.href};try{" +
        "var needle=" + quote(needle) + ";var comp=BC.composer();" +
        "o.composerClear=!!comp&&BC.norm(BC.text(comp))==='';o.isLogin=BC.isLogin();" +
        "var n=BC.norm(needle).toLowerCase();" +
        "if(n&&document.body){var parts=[];var w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);var node;" +
        "while(node=w.nextNode()){if(comp&&(node.parentNode===comp||comp.contains(node)))continue;" +
        "if(node.nodeValue)parts.push(node.nodeValue);}" +
        "var hay=BC.norm(parts.join(' ')).toLowerCase();" +
        "var probes=[n,n.substring(0,80),n.substring(0,48)];" +
        "for(var i=0;i<probes.length;i++)if(probes[i]&&hay.indexOf(probes[i])>=0){o.found=true;break;}}" +
        "}catch(e){o.err=''+e;}BC.report(o);})()";
    }

    /** Baca teks asisten terakhir (untuk Muse Talk). */
    public static final String LAST_REPLY =
        "(function(){var o={step:'reply',text:'',working:false,url:location.href};try{" +
        "var btns=document.querySelectorAll('button,[role=\"button\"]');" +
        "for(var j=0;j<btns.length;j++){var lab=((btns[j].getAttribute('aria-label')||'')+' '+(btns[j].textContent||'')).toLowerCase();" +
        "if(lab.indexOf('stop')>=0||lab.indexOf('berhenti')>=0){o.working=true;break;}}" +
        "var sels=['[data-testid*=\"assistant\" i]','[data-role=\"assistant\"]','[class*=\"assistant\" i]'," +
        "'article','[role=\"article\"]','main [class*=\"message\" i]'];" +
        "var best='';for(var s=0;s<sels.length;s++){var els=document.querySelectorAll(sels[s]);" +
        "for(var i=0;i<els.length;i++){var t=(els[i].innerText||els[i].textContent||'').trim();" +
        "if(t.length>best.length&&t.length<20000)best=t;}if(best)break;}" +
        "if(!best&&document.body)best=(document.body.innerText||'').trim().slice(-4000);" +
        "o.text=best.substring(0,6000);}catch(e){o.err=''+e;}" +
        "try{MusekuJob.onEvent(JSON.stringify(o));}catch(e){}})()";

    /** Satu langkah probe usage: laporkan teks halaman + klik menu bila perlu. */
    public static String usageStep(int tick) {
        return "(function(){var o={step:'usage',tick:" + tick + ",text:'',clicked:'',url:location.href};try{" +
        "var t=document.body?(document.body.innerText||''):'';o.text=t.substring(0,12000);" +
        "var low=t.toLowerCase();" +
        "var hasUsage=low.indexOf('usage')>=0&&(low.indexOf('token')>=0||low.indexOf('weekly')>=0||low.indexOf('limit')>=0);" +
        "if(!hasUsage){" +
        "function clickBy(words){var els=document.querySelectorAll('button,a,[role=\"button\"],[role=\"menuitem\"],li,div,span');" +
        "for(var i=0;i<els.length;i++){var lab=((els[i].getAttribute&&els[i].getAttribute('aria-label'))||'')+' '+((els[i].textContent||'').trim());" +
        "lab=lab.toLowerCase();if(lab.length>60)continue;" +
        "for(var w=0;w<words.length;w++)if(lab.indexOf(words[w])>=0){var r=els[i].getBoundingClientRect();" +
        "if(r.width>0&&r.height>0){els[i].click();return words[w];}}}return '';}" +
        "o.clicked=clickBy(['general','umum'])||clickBy(['settings','pengaturan'])||clickBy(['menu','profile','profil','account','akun']);}" +
        "}catch(e){o.err=''+e;}try{MusekuJob.onEvent(JSON.stringify(o));}catch(e){}})()";
    }

    public static final String IP_PROBE =
        "(function(){fetch('https://api.ipify.org?format=json').then(function(r){return r.json();})" +
        ".then(function(j){MusekuJob.onEvent(JSON.stringify({step:'ip',ip:j.ip||''}));})" +
        ".catch(function(e){MusekuJob.onEvent(JSON.stringify({step:'ip',ip:'',err:''+e}));});})()";

    public static String quote(String s) {
        if (s == null) return "''";
        StringBuilder sb = new StringBuilder("'");
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '\\': sb.append("\\\\"); break;
                case '\'': sb.append("\\'"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '<': sb.append("\\u003c"); break;
                default:
                    if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch));
                    else sb.append(ch);
            }
        }
        return sb.append("'").toString();
    }
}
