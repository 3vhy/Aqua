package dev.aqua.client.web.cdp;

/** The small scripts Aqua adds to pages: volume, and what the game needs to know (media, typing, cursor). */
public final class PageScripts {
    private PageScripts() {}

    /** Name of the isolated world and of the function that reports to the game (sites see neither). */
    public static final String WORLD = "aqua";
    public static final String BINDING = "aquaHost";

    /** One more host (a pattern) treated like YouTube; only tests set it. */
    public static volatile String testHost = "";

    /** True in JavaScript on pages whose own functions Aqua leaves exactly as they are. */
    private static String untouched() {
        return "/(^|\\.)youtube(-nocookie)?\\.com$" + (testHost.isEmpty() ? "" : "|^" + testHost + "$") + "/.test(location.hostname)";
    }

    /**
     * For Aqua's isolated world: the volume there. YouTube's player checks that the browser it runs in
     * is unaltered and stops the video when it is not, so on its pages {@link #sound} does nothing and
     * the volume is set on the video itself, from outside the page.
     */
    public static String level(double volume, boolean muted) {
        return "(()=>{self.aquaLevel=[" + volume + "," + muted + "];self.aquaApply&&aquaApply()})()";
    }

    /** {@link #REPORTER} with the volume it starts at. */
    public static String reporter(double volume, boolean muted) {
        return level(volume, muted) + ";" + REPORTER.replace("%UNTOUCHED%", untouched());
    }

    /**
     * Runs in the page's own world: scales what the page plays by the player's volume. The page keeps
     * seeing the volume it set itself.
     */
    public static String sound(double volume, boolean muted) {
        return """
                (()=>{const K=Symbol.for('aqua.sound');if(%s||window[K])return;
                let vol=%s,mute=%s;const M=HTMLMediaElement.prototype,want=new WeakMap(),seen=new Set(),gains=new WeakMap(),ctxs=new Set();
                const V=Object.getOwnPropertyDescriptor(M,'volume'),U=Object.getOwnPropertyDescriptor(M,'muted');
                const st=e=>{let s=want.get(e);if(!s){s={v:V.get.call(e),m:U.get.call(e)};want.set(e,s)}return s};
                const apply=e=>{const s=st(e);V.set.call(e,s.v*vol);U.set.call(e,s.m||mute)};
                Object.defineProperty(M,'volume',{configurable:true,enumerable:true,get(){return st(this).v},set(x){V.set.call(this,x);st(this).v=+x;apply(this)}});
                Object.defineProperty(M,'muted',{configurable:true,enumerable:true,get(){return st(this).m},set(x){st(this).m=!!x;apply(this)}});
                const add=e=>{if(e instanceof HTMLMediaElement){apply(e);seen.add(new WeakRef(e))}};
                const play=M.play;M.play=function(){add(this);return play.apply(this,arguments)};
                for(const t of ['loadstart','play'])document.addEventListener(t,e=>add(e.target),true);
                if(window.AudioNode){const c=AudioNode.prototype.connect,d=AudioNode.prototype.disconnect;
                const gain=n=>{let g=gains.get(n.context);if(!g){g=n.context.createGain();g.gain.value=mute?0:vol;c.call(g,n.context.destination);gains.set(n.context,g);ctxs.add(new WeakRef(g))}return g};
                const out=x=>x instanceof AudioDestinationNode&&!(window.OfflineAudioContext&&x.context instanceof OfflineAudioContext);
                AudioNode.prototype.connect=function(x,...r){if(out(x)&&gains.get(this.context)!==this){c.call(this,gain(this),...r);return x}return c.call(this,x,...r)};
                AudioNode.prototype.disconnect=function(x,...r){return out(x)?d.call(this,gain(this),...r):(arguments.length?d.call(this,x,...r):d.call(this))}}
                Object.defineProperty(window,K,{value:(v,m)=>{vol=v;mute=m;document.querySelectorAll('video,audio').forEach(add);
                for(const r of seen){const e=r.deref();e?apply(e):seen.delete(r)}for(const r of ctxs){const g=r.deref();g?g.gain.value=m?0:v:ctxs.delete(r)}
                for(let i=0;i<frames.length;i++)try{frames[i][K]&&frames[i][K](v,m)}catch(e){}}})})()
                """.formatted(untouched(), Double.toString(volume), muted);
    }

    public static String setSound(double volume, boolean muted) {
        return "window[Symbol.for('aqua.sound')]&&window[Symbol.for('aqua.sound')](" + volume + "," + muted + ")";
    }

    /** Runs in Aqua's isolated world: reports the playing media, whether a text field has the focus, and the cursor. */
    private static final String REPORTER = """
            (()=>{if(self.aquaOn)return;self.aquaOn=1;const top_=window===top,id=Math.random().toString(36).slice(2,8);
            const send=o=>{try{aquaHost(JSON.stringify(o))}catch(e){}};
            if(top_){let ti='',wait=0;const title=()=>{wait=0;if(document.title!==ti){ti=document.title;send({title:ti.slice(0,ti.startsWith('AQC1|')?4096:300)})}};
            const watch=()=>{title();new MutationObserver(()=>{if(!wait)wait=setTimeout(title,60)}).observe(document.head||document.documentElement,{childList:true,subtree:true,characterData:true})};
            document.readyState==='loading'?addEventListener('DOMContentLoaded',watch):watch()}
            let cur='',last='',timer=0;const media=new Set();
            const cursor=e=>{const t=e.composedPath()[0];if(!(t instanceof Element))return;let c=getComputedStyle(t).cursor;
            if(c==='auto'){c=t.closest('a[href]')?'pointer':t.matches('input:not([type=button]):not([type=submit]):not([type=checkbox]):not([type=radio]):not([type=range]):not([type=file]):not([type=image]):not([type=color]),textarea,[contenteditable=""],[contenteditable=true]')?'text':'default'}
            c=c.split(',').pop().trim();if(c!==cur){cur=c;send({cursor:c})}};
            addEventListener('mousemove',cursor,{capture:true,passive:true});
            let edit=null;const editing=()=>{let a=document.activeElement;while(a&&a.shadowRoot&&a.shadowRoot.activeElement)a=a.shadowRoot.activeElement;
            const y=!!a&&(a.isContentEditable||a.tagName==='TEXTAREA'||a.tagName==='INPUT'&&!/^(button|submit|checkbox|radio|range|file|image|color|reset)$/.test(a.type));
            if(y!==edit&&(y||edit!==null)){edit=y;send({f:id,edit:y})}else edit=y};
            addEventListener('focusin',editing,true);addEventListener('focusout',()=>setTimeout(editing,0),true);
            const area=e=>{const r=e.getBoundingClientRect();return r.width*r.height};
            const report=()=>{let best=null,a=-1;for(const e of media){if(!e.isConnected&&e.paused){media.delete(e);continue}
            const s=(e.paused||e.ended?0:1e9)+(e instanceof HTMLVideoElement?area(e):0);if(s>a){a=s;best=e}}
            let o={f:id,media:0};if(best){const r=best.getBoundingClientRect(),v=best instanceof HTMLVideoElement;
            o={f:id,media:1,playing:!best.paused&&!best.ended,video:v,t:Math.round(best.currentTime*2)/2,d:isFinite(best.duration)?best.duration:0,
            vw:v?best.videoWidth:0,vh:v?best.videoHeight:0};if(top_)o.r=[r.x,r.y,r.width,r.height].map(Math.round)}
            const s=JSON.stringify(o);if(s!==last||o.playing){last=s;send(o)}if(!media.size&&timer){clearInterval(timer);timer=0}};
            const on=e=>{if(e.target instanceof HTMLMediaElement){media.add(e.target);report();if(!timer)timer=setInterval(report,400)}};
            for(const t of ['play','playing','pause','ended','emptied'])addEventListener(t,on,true);
            document.querySelectorAll('video,audio').forEach(e=>{if(!e.paused)on({target:e})});
            self.aquaPlayPause=()=>{let b=null,a=-1;for(const e of media){const s=(e.paused?0:1e9)+area(e);if(s>a){a=s;b=e}}
            if(!b)b=document.querySelector('video,audio');if(b)b.paused?b.play():b.pause()};
            if(%UNTOUCHED%){const own=new Map();let n=0,since=0;
            const set=e=>{const [v,m]=self.aquaLevel;let s=own.get(e);if(!s){if(v===1&&!m)return;s={v:e.volume,at:e.volume,hush:false};own.set(e,s)}
            s.at=s.v*v;if(Math.abs(e.volume-s.at)>.002)e.volume=s.at;
            if(m){if(!e.muted){s.hush=true;e.muted=true}}else if(s.hush){s.hush=false;e.muted=false}};
            self.aquaApply=()=>{for(const e of own.keys())if(!e.isConnected&&e.paused)own.delete(e);new Set([...media,...own.keys(),...document.querySelectorAll('video,audio')]).forEach(set)};
            for(const t of ['loadstart','play'])addEventListener(t,e=>{if(e.target instanceof HTMLMediaElement)set(e.target)},true);
            addEventListener('volumechange',e=>{const s=own.get(e.target);if(!s)return;const now=Date.now();if(now-since>1000){since=now;n=0}if(++n>20)return;
            if(Math.abs(e.target.volume-s.at)>.002)s.v=e.target.volume;set(e.target)},true);
            let where='',at=0,said=false;setInterval(()=>{const u=location.pathname+(new URLSearchParams(location.search).get('v')||'');if(u!==where){where=u;at=0}
            const v=document.querySelector('video');if(v&&v.currentTime>0&&!document.querySelector('.ad-showing'))at=v.currentTime;
            const b=document.querySelector('.ytp-error'),y=at>0&&!!b&&b.getClientRects().length>0;if(y!==said){said=y;send({stopped:y,t:at})}},1000)}
            })()
            """;

    /** The selected text, except in password fields. */
    public static final String SELECTION = """
            (()=>{let a=document.activeElement;while(a&&a.shadowRoot&&a.shadowRoot.activeElement)a=a.shadowRoot.activeElement;
            if(a&&a.type==='password')return '';try{if(a&&typeof a.selectionStart==='number')return a.value.substring(a.selectionStart,a.selectionEnd)}catch(e){}
            return String(getSelection())})()
            """;
}
