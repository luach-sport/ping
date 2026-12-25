package com.luachsport.ping;

import android.Manifest;
import android.os.Build;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** The web app's door to the mesh (www/js/link/bridge.js). Event: "update" whenever something changed. */
@CapacitorPlugin(name = "Ping", permissions = {
    @Permission(alias = "bt", strings = { "android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_ADVERTISE" }),
    @Permission(alias = "location", strings = { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }),
    @Permission(alias = "notifications", strings = { "android.permission.POST_NOTIFICATIONS" }),
    @Permission(alias = "storage", strings = { "android.permission.WRITE_EXTERNAL_STORAGE" }),
    @Permission(alias = "mic", strings = { "android.permission.RECORD_AUDIO" })
})
public class MeshPlugin extends Plugin {
    private Mesh mesh;

    @Override
    public void load() {
        mesh = Mesh.get(getContext());
        mesh.setListener(s -> notifyListeners("update", js(s), true));
        ensureRunning();
        mesh.updater.checkOnline(false);
    }

    private void ensureRunning() {
        if (mesh.joined() && mesh.wantsRunning() && Phone.blePermsOk(getContext())) MeshService.start(getContext());
    }

    private static JSObject js(JSONObject o) {
        try { return new JSObject(o.toString()); } catch (Exception e) { return new JSObject(); }
    }

    private void fail(PluginCall call, Exception e) {
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        call.reject(m);
    }

    @PluginMethod public void state(PluginCall call) { call.resolve(js(mesh.state())); }

    @PluginMethod public void env(PluginCall call) { call.resolve(js(Phone.env(getContext()))); }

    @PluginMethod public void view(PluginCall call) {
        try {
            if (mesh.node == null) { call.resolve(new JSObject()); return; }
            call.resolve(js(mesh.node.view()));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void chat(PluginCall call) {
        try {
            JSObject r = new JSObject();
            r.put("items", mesh.node.chat(call.getString("chat", ""), call.getInt("max", 400)));
            call.resolve(r);
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void image(PluginCall call) {
        String img = mesh.node == null ? null : mesh.node.image(call.getString("k", ""));
        JSObject r = new JSObject();
        r.put("data", img == null ? "" : img);
        call.resolve(r);
    }

    @PluginMethod public void create(PluginCall call) {
        try {
            mesh.create(call.getString("netName", ""), call.getString("name", ""), call.getString("shiur", ""));
            call.resolve(js(mesh.state()));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void join(PluginCall call) {
        try {
            mesh.join(call.getString("code", ""), call.getString("name", ""), call.getString("shiur", ""));
            call.resolve(js(mesh.state()));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void restore(PluginCall call) {
        try {
            mesh.restore(call.getString("code", ""), call.getString("password", ""));
            call.resolve(js(mesh.state()));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void backup(PluginCall call) {
        try {
            long t = mesh.backup(call.getString("password", ""));
            JSObject r = new JSObject();
            r.put("t", t);
            call.resolve(r);
        } catch (Exception e) { fail(call, e); }
    }

    /** photo: Base64 JPEG, "" to remove it, or leave it out to keep the current one. */
    @PluginMethod public void profile(PluginCall call) {
        act(call, () -> mesh.node.profile(call.getString("name", ""), call.getString("shiur", ""), call.getString("about", ""), call.getString("photo", null)));
    }

    /** chat: "main", a person's id, or "g:<group>". mn: the tagged user ids. */
    @PluginMethod public void send(PluginCall call) {
        act(call, () -> mesh.node.send(call.getString("chat", ""), call.getString("x", ""), call.getString("i", null), call.getString("q", null),
            call.getArray("mn") == null ? null : list(call.getArray("mn"))));
    }

    @PluginMethod public void minyan(PluginCall call) {
        act(call, () -> mesh.node.minyan(call.getString("tf", ""), call.getString("pl", ""), call.getLong("w", System.currentTimeMillis()),
            call.getInt("need", 1), call.getString("x", "")));
    }

    @PluginMethod public void joinMinyan(PluginCall call) { act(call, () -> mesh.node.joinMinyan(call.getString("k", ""), call.getBoolean("on", true))); }

    @PluginMethod public void board(PluginCall call) { act(call, () -> mesh.node.board(call.getArray("s"))); }

    @PluginMethod public void react(PluginCall call) { act(call, () -> mesh.node.react(call.getString("k", ""), call.getString("e", ""))); }
    @PluginMethod public void openNotifSettings(PluginCall call) { screen(call, Phone.openNotifSettings(getActivity())); }
    @PluginMethod public void testNotif(PluginCall call) {
        mesh.h.postDelayed(() -> Alerts.test(getContext()), 4_000);
        call.resolve(new JSObject());
    }
    @PluginMethod public void edit(PluginCall call) { act(call, () -> mesh.node.edit(call.getString("k", ""), call.getString("x", ""))); }

    /** The chat a tapped notification wants to open (once), or "". */
    @PluginMethod public void takeChat(PluginCall call) {
        JSObject r = new JSObject();
        String c = MainActivity.pendingChat;
        MainActivity.pendingChat = null;
        r.put("chat", c == null ? "" : c);
        call.resolve(r);
    }

    /** What another app shared into Ping: {img, x, wait} (wait = the picture is still being read). Once. */
    @PluginMethod public void takeShared(PluginCall call) {
        JSObject r = new JSObject();
        String img = MainActivity.sharedImage, x = MainActivity.sharedText;
        boolean wait = "".equals(img);
        if (!wait) { MainActivity.sharedImage = null; MainActivity.sharedText = null; }
        r.put("img", img == null ? "" : img);
        r.put("x", wait || x == null ? "" : x);
        r.put("wait", wait);
        call.resolve(r);
    }

    /** Saves a picture (Base64 JPEG, or the picture of a message/status/profile by key) into the gallery. */
    @PluginMethod public void saveImage(PluginCall call) {
        if (Gallery.needsPermission() && getPermissionState("storage") != com.getcapacitor.PermissionState.GRANTED) {
            requestPermissionForAlias("storage", call, "saveImageGo");
            return;
        }
        saveImageGo(call);
    }

    @PermissionCallback
    private void saveImageGo(PluginCall call) {
        String b64 = call.getString("b64", "");
        if (b64.isEmpty() && mesh.node != null) b64 = mesh.node.image(call.getString("k", ""));
        boolean ok = b64 != null && !b64.isEmpty() && Gallery.save(getContext(), b64, call.getString("name", "ping"));
        screen(call, ok);
    }

    /** Chats with no notifications (only when someone tags me). */
    @PluginMethod public void mute(PluginCall call) {
        try {
            mesh.setMuted(list(call.getArray("chats")));
            call.resolve();
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void search(PluginCall call) {
        try {
            JSObject r = new JSObject();
            r.put("items", mesh.node == null ? new org.json.JSONArray() : mesh.node.search(call.getString("q", ""), call.getInt("max", 60)));
            call.resolve(r);
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void forward(PluginCall call) { act(call, () -> mesh.node.forward(call.getString("chat", ""), call.getString("x", ""), call.getString("i", null))); }
    @PluginMethod public void sticker(PluginCall call) { act(call, () -> mesh.node.sticker(call.getString("chat", ""), call.getString("id", ""))); }
    @PluginMethod public void gif(PluginCall call) { act(call, () -> mesh.node.gif(call.getString("chat", ""), call.getString("i", ""), call.getString("x", ""))); }
    @PluginMethod public void once(PluginCall call) { act(call, () -> mesh.node.once(call.getString("chat", ""), call.getString("i", ""))); }
    @PluginMethod public void pin(PluginCall call) { act(call, () -> mesh.node.pin(call.getString("chat", ""), call.getString("k", ""))); }

    @PluginMethod public void openedOnce(PluginCall call) {
        try { mesh.openedOnce(call.getString("k", "")); call.resolve(); } catch (Exception e) { fail(call, e); }
    }

    /** The screen can't be photographed while a picture that opens once is shown. */
    @PluginMethod public void secure(PluginCall call) {
        final boolean on = call.getBoolean("on", false);
        getActivity().runOnUiThread(() -> {
            if (on) getActivity().getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            else getActivity().getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        });
        call.resolve();
    }

    // ---------- voice messages ----------
    private final Voice voice = new Voice();

    @PluginMethod public void voiceStart(PluginCall call) {
        if (getPermissionState("mic") != com.getcapacitor.PermissionState.GRANTED) { requestPermissionForAlias("mic", call, "voiceGo"); return; }
        voiceGo(call);
    }

    @PermissionCallback
    private void voiceGo(PluginCall call) {
        if (getPermissionState("mic") != com.getcapacitor.PermissionState.GRANTED) { call.reject("no mic"); return; }
        try { voice.start(getContext()); call.resolve(); } catch (Exception e) { voice.cancel(); fail(call, e); }
    }

    /** Stops; send = true sends it to the chat. Resolves {sent, s}. */
    @PluginMethod public void voiceStop(PluginCall call) {
        Object[] v = voice.stop();
        JSObject r = new JSObject();
        if (v == null || !call.getBoolean("send", true)) { r.put("sent", false); call.resolve(r); return; }
        try {
            mesh.node.voice(call.getString("chat", ""), (String) v[0], (Integer) v[1]);
            mesh.changed();
            r.put("sent", true);
            r.put("s", v[1]);
            call.resolve(r);
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void voiceFwd(PluginCall call) { act(call, () -> mesh.node.voice(call.getString("chat", ""), call.getString("i", ""), call.getInt("s", 1))); }

    @PluginMethod public void voiceCancel(PluginCall call) { voice.cancel(); call.resolve(); }

    @PluginMethod public void like(PluginCall call) { act(call, () -> mesh.node.like(call.getString("k", ""), call.getBoolean("on", true))); }

    @PluginMethod public void poll(PluginCall call) {
        act(call, () -> mesh.node.poll(call.getString("chat", ""), call.getString("x", ""), list(call.getArray("po")), call.getBoolean("pm", false)));
    }

    @PluginMethod public void vote(PluginCall call) {
        act(call, () -> {
            List<Integer> c = new ArrayList<>();
            com.getcapacitor.JSArray a = call.getArray("c");
            for (int i = 0; a != null && i < a.length(); i++) c.add(a.getInt(i));
            return mesh.node.vote(call.getString("k", ""), c);
        });
    }

    @PluginMethod public void groupPhoto(PluginCall call) {
        act(call, () -> mesh.node.groupPhoto(call.getString("g", "").replaceFirst("^g:", ""), call.getString("photo", "")));
    }

    @PluginMethod public void groupRules(PluginCall call) {
        act(call, () -> mesh.node.groupRules(call.getString("g", "").replaceFirst("^g:", ""), call.getBoolean("only", false)));
    }

    @PluginMethod public void status(PluginCall call) {
        act(call, () -> mesh.node.status(call.getString("x", ""), call.getString("i", null), call.getInt("bg", 0)));
    }

    @PluginMethod public void statusSeen(PluginCall call) {
        try {
            if (mesh.node != null && mesh.node.statusViewed(list(call.getArray("keys"))) > 0) mesh.changed();
            call.resolve();
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void read(PluginCall call) {
        try {
            mesh.read(call.getString("chat", ""), call.getLong("upTo", System.currentTimeMillis()));
            call.resolve();
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void createGroup(PluginCall call) {
        try {
            if (mesh.node == null) throw new IllegalStateException("not joined");
            Env e = mesh.node.createGroup(call.getString("name", ""), list(call.getArray("members")));
            JSONObject c = e.content(mesh.node.net.key);
            mesh.changed();
            JSObject r = new JSObject();
            r.put("chat", "g:" + c.getString("g"));
            call.resolve(r);
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void editGroup(PluginCall call) {
        act(call, () -> mesh.node.editGroup(call.getString("g", "").replaceFirst("^g:", ""), call.getString("name", null),
            call.getArray("members") == null ? null : list(call.getArray("members")), call.getArray("admins") == null ? null : list(call.getArray("admins"))));
    }

    @PluginMethod public void leaveGroup(PluginCall call) { act(call, () -> mesh.node.leaveGroup(call.getString("g", "").replaceFirst("^g:", ""))); }

    private static List<String> list(com.getcapacitor.JSArray a) {
        List<String> l = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) l.add(a.optString(i));
        return l;
    }

    @PluginMethod public void del(PluginCall call) { act(call, () -> mesh.node.delete(call.getString("k", ""))); }

    @PluginMethod public void ban(PluginCall call) { act(call, () -> mesh.node.ban(call.getString("u", ""), call.getBoolean("on", true))); }

    private interface Act { Object run() throws Exception; }

    private void act(PluginCall call, Act a) {
        try {
            if (mesh.node == null) throw new IllegalStateException("not joined");
            a.run();
            mesh.changed();
            call.resolve(js(mesh.state()));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void run(PluginCall call) {
        boolean on = call.getBoolean("on", true);
        mesh.setRunning(on);
        if (on) ensureRunning(); else MeshService.stop(getContext());
        mesh.changed();
        call.resolve(js(mesh.state()));
    }

    @PluginMethod public void leave(PluginCall call) {
        MeshService.stop(getContext());
        mesh.leave();
        call.resolve(js(mesh.state()));
    }

    // ---------- permissions and settings screens ----------
    @PluginMethod public void requestPerms(PluginCall call) {
        List<String> a = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) a.add("bt"); else a.add("location");
        if (Build.VERSION.SDK_INT >= 33) a.add("notifications");
        requestPermissionForAliases(a.toArray(new String[0]), call, "permsDone");
    }

    @PermissionCallback
    private void permsDone(PluginCall call) {
        ensureRunning();
        call.resolve(js(Phone.env(getContext())));
    }

    @PluginMethod public void enableBt(PluginCall call) { screen(call, Phone.enableBt(getActivity())); }

    @PluginMethod public void openLocation(PluginCall call) { screen(call, Phone.openLocation(getActivity())); }

    @PluginMethod public void openBattery(PluginCall call) { screen(call, Phone.openBattery(getActivity())); }

    @PluginMethod public void openAutostart(PluginCall call) { screen(call, Phone.openAutostart(getActivity())); }

    @PluginMethod public void openAppSettings(PluginCall call) { screen(call, Phone.openAppSettings(getActivity())); }

    @PluginMethod public void openUrl(PluginCall call) { screen(call, Phone.openUrl(getActivity(), call.getString("url", ""))); }
    @PluginMethod public void shareApp(PluginCall call) { screen(call, Phone.shareApp(getActivity(), mesh.updater.shareFile(), mesh.updater.shareName())); }

    @PluginMethod public void checkUpdate(PluginCall call) {
        mesh.updater.checkOnline(true);
        call.resolve(js(mesh.state()));
    }

    @PluginMethod public void installUpdate(PluginCall call) { screen(call, mesh.updater.install(getActivity())); }

    /** The user saw that the phone had closed the app in the background. */
    @PluginMethod public void closedSeen(PluginCall call) {
        Alive.seen(getContext());
        mesh.changed();
        call.resolve(js(mesh.state()));
    }

    @PluginMethod public void restart(PluginCall call) {
        MeshService.stop(getContext());
        mesh.h.postDelayed(this::ensureRunning, 800);
        call.resolve();
    }

    private void screen(PluginCall call, boolean ok) {
        JSObject r = new JSObject();
        r.put("ok", ok);
        call.resolve(r);
    }
}
