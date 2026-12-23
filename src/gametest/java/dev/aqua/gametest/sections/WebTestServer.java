package dev.aqua.gametest.sections;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Small pages for the browser tests, served by the test itself. Pages report back by fetching /log. */
final class WebTestServer implements AutoCloseable {
    private final HttpServer server;
    final List<String> log = new CopyOnWriteArrayList<>();
    final List<String> agents = new CopyOnWriteArrayList<>();

    private static final String HEAD = "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>"
            + "<style>body{margin:0;font:18px system-ui,sans-serif;background:#10141c;color:#eef}a{color:#7cc4ff}button,input{font:inherit}</style>"
            + "<script>const say=s=>fetch('/log?'+encodeURIComponent(s))</script>";

    WebTestServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        page("/", "Aqua test page", """
                <canvas id=c width=390 height=300 style="display:block"></canvas>
                <div style="padding:16px"><p id=n>Canvas animation</p><input id=i placeholder="Type here" style="width:300px;height:40px">
                <p><button id=b style="width:200px;height:48px">Press</button></p>
                <p><a id=next href="/two">Second page</a> <a id=pop href="/pop" target=_blank>New tab</a></p></div>
                <div id=tail style="height:4000px;background:linear-gradient(#10141c,#2468ff)"></div>
                <script>let k=0;const x=c.getContext('2d');(function f(){k++;x.fillStyle='hsl('+k%360+' 70% 50%)';x.fillRect(0,0,390,300);x.fillStyle='#fff';
                x.font='600 72px sans-serif';x.fillText(k,30,110);requestAnimationFrame(f)})();
                i.oninput=()=>say('input '+i.value);i.onkeydown=e=>say('key '+e.key+' '+e.code+' '+e.keyCode+(e.ctrlKey?' ctrl':''));
                b.onclick=e=>say('click '+Math.round(e.clientX)+','+Math.round(e.clientY)+' '+e.pointerType);
                let s=0;setInterval(()=>{if(Math.round(scrollY)!==s){s=Math.round(scrollY);say('scroll '+s)}},100);
                say('size '+innerWidth+'x'+innerHeight+' '+devicePixelRatio+' touch '+navigator.maxTouchPoints)</script>
                """);
        page("/two", "Second", "<h1>Second page</h1><script>say('two')</script>");
        page("/pop", "Pop-up", "<h1>Pop-up</h1><script>say('pop opener '+!!window.opener);setTimeout(()=>say('pop '+innerWidth),300)</script>");
        page("/dialogs", "Dialogs", """
                <button id=b style="width:300px;height:200px">Ask</button><a id=d href="/file" style="display:block;height:100px">File</a>
                <script>b.onclick=()=>{const a=confirm('Shall we?');const p=prompt('Name?','Steve');say('answers '+a+' '+p)}</script>""");
        page("/video", "Video", """
                <video id=v playsinline style="width:360px;height:203px;margin:60px 15px 0;background:#000;display:block"></video>
                <button id=b style="width:200px;height:60px;margin:15px">Play</button><button id=f style="width:120px;height:60px">Full</button>
                <script>const c=document.createElement('canvas');c.width=640;c.height=360;const x=c.getContext('2d');let k=0;
                setInterval(()=>{k++;const g=x.createLinearGradient(0,0,640,360);g.addColorStop(0,'hsl('+k*2+' 80% 55%)');g.addColorStop(1,'hsl('+(k*2+90)+' 80% 35%)');
                x.fillStyle=g;x.fillRect(0,0,640,360);x.fillStyle='#fff';x.beginPath();x.arc(320+200*Math.cos(k/15),180+90*Math.sin(k/9),36,0,7);x.fill()},33);
                b.onclick=()=>{v.srcObject=c.captureStream(30);v.volume=.8;v.play();setTimeout(()=>say('page volume '+v.volume+' muted '+v.muted),300)};
                f.onclick=()=>v.requestFullscreen().then(()=>setTimeout(()=>say('full '+innerWidth+'x'+innerHeight),500));
                document.onvisibilitychange=()=>say('visibility '+document.visibilityState)</script>""");
        page("/watch", "Stops", """
                <div id=p style="width:390px;height:220px;background:#000"><video id=v muted playsinline style="width:390px;height:220px"></video></div>
                <script>const c=document.createElement('canvas'),x=c.getContext('2d');setInterval(()=>x.fillRect(0,0,Math.random()*99,99),40);
                say('watch '+location.search+' native '+/native code/.test(Function.prototype.toString.call(HTMLMediaElement.prototype.play)));
                v.srcObject=c.captureStream(25);v.play();setTimeout(()=>{p.innerHTML='<div class=ytp-error style="height:220px;color:#fff">Something went wrong. Refresh or try again later.</div>'},3500)</script>""");
        page("/escape", "Escape", "<p>Tries addresses it must not reach</p><script>location.href=decodeURIComponent(location.search.slice(1))</script>");
        server.createContext("/file", e -> {
            e.getResponseHeaders().set("Content-Disposition", "attachment; filename=secret.zip");
            e.sendResponseHeaders(200, 4);
            e.getResponseBody().write(new byte[4]);
            e.close();
        });
        server.createContext("/log", e -> {
            log.add(e.getRequestURI().getQuery());
            e.sendResponseHeaders(204, -1);
            e.close();
        });
        server.start();
    }

    private void page(String path, String title, String body) {
        byte[] b = (HEAD + "<title>" + title + "</title><body>" + body).getBytes(StandardCharsets.UTF_8);
        server.createContext(path, e -> {
            if (!e.getRequestURI().getPath().equals(path)) {
                e.sendResponseHeaders(404, -1);
                e.close();
                return;
            }
            agents.add(String.valueOf(e.getRequestHeaders().getFirst("User-Agent")));
            e.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            e.sendResponseHeaders(200, b.length);
            e.getResponseBody().write(b);
            e.close();
        });
    }

    int port() {
        return server.getAddress().getPort();
    }

    String url(String path) {
        return "http://127.0.0.1:" + port() + path;
    }

    boolean logged(String part) {
        return log.stream().anyMatch(s -> s != null && s.contains(part));
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
