package dev.aqua.client.stream.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.util.Problems;
import dev.aqua.client.web.WebEngine;
import dev.aqua.client.web.WebView;
import org.jetbrains.annotations.Nullable;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Reads the public chat page of a stream in Aqua's own browser, as any visitor sees it. Nothing is
 * typed, clicked or sent: a small script looks at the chat rows that are on the page and passes new
 * ones on through the page's title. If the site shows a sign-in, a check or no chat, there is nothing
 * to read, and the status says so; the page can be shown to the player to deal with it themselves.
 */
public final class WebChatSource implements ChatSource {
    private static final int EVERY_TICKS = 8;
    private static final String MARK = "AQC1|";

    /** YouTube's pop-out chat (the in-game test points these two at a local page). */
    public static volatile String youtubePage = "https://www.youtube.com/live_chat?is_popout=1&v=";
    public static volatile String tiktokPage = "https://www.tiktok.com/@%s/live";

    private final Platform platform;
    private final String url;
    private final String target;
    private Status status = Status.OFF;
    private String detail = "";
    @Nullable private WebView view;
    private int ticks;
    private long ack;
    private long received;
    private long startedAt;
    private long sawChat;
    private int attempt;
    private long retryAt;

    private WebChatSource(Platform platform, String url, String target) {
        this.platform = platform;
        this.url = url;
        this.target = target;
    }

    /** YouTube's own pop-out chat page for a live video, or null if the text has no video in it. */
    @Nullable
    public static WebChatSource youtube(String videoLink) {
        String id = YouTubeSource.videoId(videoLink);
        return id == null ? null : new WebChatSource(Platform.YOUTUBE, youtubePage + id, "video " + id);
    }

    /** A TikTok user's live page, or null if the text is not a user name or link. */
    @Nullable
    public static WebChatSource tiktok(String userOrLink) {
        String s = userOrLink == null ? "" : userOrLink.strip();
        int at = s.indexOf('@');
        if (at >= 0) {
            s = s.substring(at + 1);
        }
        s = s.split("[/?#]", 2)[0].toLowerCase(Locale.ROOT);
        return s.matches("[a-z0-9_.]{2,24}")
                ? new WebChatSource(Platform.TIKTOK, tiktokPage.replace("%s", URLEncoder.encode(s, StandardCharsets.UTF_8)), "@" + s) : null;
    }

    @Override
    public Platform platform() {
        return platform;
    }

    @Override
    public String target() {
        return target;
    }

    @Override
    public Status status() {
        return status;
    }

    @Override
    public String detail() {
        return detail;
    }

    @Override
    public long received() {
        return received;
    }

    /** The page, so it can be shown to the player (sign in, close a pop-up). */
    @Nullable
    public WebView view() {
        return view;
    }

    @Override
    public void start() {
        stop();
        attempt = 0;
        received = 0;
        open();
    }

    private void open() {
        ack = 0;
        ticks = 0;
        sawChat = 0;
        startedAt = System.currentTimeMillis();
        if (!WebEngine.available()) {
            status = Status.FAILED;
            detail = "Needs the in-game browser. " + WebEngine.unavailableReason();
            return;
        }
        try {
            view = WebEngine.open(url, 420, 720, 1f, false);
            view.setMuted(true);
            status = Status.CONNECTING;
            detail = "Opening the chat page";
        } catch (RuntimeException e) {
            status = Status.FAILED;
            detail = "The in-game browser could not open the page";
            Problems.report("Chat page could not be opened", e);
        }
    }

    @Override
    public void stop() {
        close();
        status = Status.OFF;
        detail = "";
    }

    private void close() {
        if (view != null) {
            view.close();
            view = null;
        }
    }

    @Override
    public void tick() {
        if (view == null) {
            if (retryAt > 0 && System.currentTimeMillis() > retryAt) {
                retryAt = 0;
                open();
            }
            return;
        }
        if (++ticks % EVERY_TICKS != 0) {
            return;
        }
        String err = view.error();
        if (err != null) {
            close();
            attempt++;
            long wait = Net.backoffMs(attempt + 2);
            retryAt = System.currentTimeMillis() + wait;
            status = attempt > 4 ? Status.FAILED : Status.RETRYING;
            detail = ChatText.clean(err, 60) + ". Trying again in " + Math.max(1, wait / 1000) + " s";
            return;
        }
        read(view.title());
        view.run(script(platform, ack));
        long now = System.currentTimeMillis();
        if (sawChat > 0 && now - sawChat < 15_000) {
            attempt = 0;
            status = Status.LIVE;
            detail = "Reading the chat page";
        } else if (now - startedAt > 20_000) {
            status = Status.FAILED;
            detail = "The page shows no chat. Open the page: it may ask you to sign in, or the stream may be offline";
        }
    }

    /** Takes a batch out of the page's title: {@code AQC1|sequence|{"c":chat seen,"m":[[id,name,text,role,old],...]}}. */
    void read(@Nullable String title) {
        if (title == null || !title.startsWith(MARK)) {
            return;
        }
        int bar = title.indexOf('|', MARK.length());
        if (bar < 0) {
            return;
        }
        try {
            long seq = Long.parseLong(title.substring(MARK.length(), bar));
            JsonObject o = JsonParser.parseString(title.substring(bar + 1)).getAsJsonObject();
            if (o.has("c") && o.get("c").getAsInt() > 0) {
                sawChat = System.currentTimeMillis();
            }
            if (seq <= ack) {
                return;
            }
            ack = seq;
            JsonArray list = o.getAsJsonArray("m");
            for (JsonElement e : list) {
                JsonArray a = e.getAsJsonArray();
                String name = ChatText.name(a.get(1).getAsString().replaceFirst("^@", ""));
                String role = a.get(3).getAsString();
                received++;
                ChatHub.get().offer(new ChatMessage(platform, name.toLowerCase(Locale.ROOT), name, ChatText.message(a.get(2).getAsString()), 0,
                        role.contains("moderator"), role.contains("owner"), role.contains("member"), a.get(4).getAsInt() == 1,
                        ChatText.clean(a.get(0).getAsString(), 120), System.currentTimeMillis()));
            }
        } catch (RuntimeException e) {
            // A title cut short by the browser: the same batch is offered again next time.
            ack = Math.max(0, ack);
        }
    }

    /** Looks at the rows on the page, keeps those not seen before, and writes one batch into the title. */
    static String script(Platform p, long ack) {
        boolean yt = p == Platform.YOUTUBE;
        String rows = yt ? "yt-live-chat-text-message-renderer" : "[data-e2e=\"chat-message\"]";
        String list = yt ? "yt-live-chat-item-list-renderer" : "[data-e2e=\"chat-room\"],[data-e2e=\"chat-message\"],[class*=\"DivChatRoom\"]";
        String name = yt ? "#author-name" : "[data-e2e=\"message-owner-name\"]";
        String text = yt ? "#message" : "";
        return "(function(ack){try{var w=window,a=w.__aqc||(w.__aqc={q:[],s:new WeakSet(),n:0,b:null,f:true,i:0});"
                + "var T=function(e){if(!e)return'';var o='';e.childNodes.forEach(function(c){if(c.nodeType===3)o+=c.nodeValue;"
                + "else if(c.tagName==='IMG')o+=c.getAttribute('alt')||'';else if(c.nodeType===1)o+=T(c);});return o;};"
                + "document.querySelectorAll('" + rows + "').forEach(function(r){if(a.s.has(r))return;a.s.add(r);"
                + "var ne=r.querySelector('" + name + "');if(!ne)return;var n=T(ne).trim(),t="
                + (text.isEmpty() ? "T(r).trim();if(t.indexOf(n)>=0)t=t.slice(t.indexOf(n)+n.length).trim();"
                        : "T(r.querySelector('" + text + "')).trim();")
                + "if(!n||!t)return;a.q.push([r.id||('r'+(a.i++)+n),n.slice(0,60),t.slice(0,240),r.getAttribute('author-type')||'',a.f?1:0]);"
                + "if(a.q.length>1500)a.q.shift();});"
                + "var c=document.querySelector('" + list + "')?1:0;if(c)a.f=false;"
                + "if(a.b&&ack>=a.n)a.b=null;if(!a.b&&a.q.length){a.b=[];"
                // Browsers cut titles off at about 4,000 characters.
                + "while(a.q.length&&a.b.length<30&&JSON.stringify(a.b).length<3000)a.b.push(a.q.shift());a.n++;}"
                + "document.title='" + MARK + "'+a.n+'|'+JSON.stringify({c:c,m:a.b||[]});}catch(e){}})(" + ack + ")";
    }
}
