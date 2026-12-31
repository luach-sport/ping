package com.luachsport.ping;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.PermissionCallback;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/**
 * The part of the plugin that deals with files, the phone book, the backup file and a shared phone.
 * MeshPlugin (the one the screens talk to) goes on from here.
 */
public abstract class PhonePlugin extends Plugin {
    Mesh mesh;
    final Voice voice = new Voice();

    static JSObject js(JSONObject o) {
        try { return new JSObject(o.toString()); } catch (Exception e) { return new JSObject(); }
    }

    static void fail(PluginCall call, Exception e) {
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        call.reject(m);
    }

    static void screen(PluginCall call, boolean ok) {
        JSObject r = new JSObject();
        r.put("ok", ok);
        call.resolve(r);
    }

    static List<String> list(JSArray a) {
        List<String> l = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) l.add(a.optString(i));
        return l;
    }

    interface Act { Object run() throws Exception; }

    void act(PluginCall call, Act a) {
        try {
            if (mesh.node == null) throw new IllegalStateException("not joined");
            if (mesh.locked()) throw new IllegalStateException("locked");
            a.run();
            mesh.changed();
            call.resolve(js(mesh.state()));
        } catch (Exception e) { fail(call, e); }
    }

    // ---------- sound and files in messages ----------
    /** A recorded or chosen sound: {chat, i, s, wv, nm}. */
    @PluginMethod public void sound(PluginCall call) {
        act(call, () -> mesh.node.voice(call.getString("chat", ""), call.getString("i", ""), call.getInt("s", 1), call.getString("wv", ""), call.getString("nm", "")));
    }

    @PluginMethod public void soundStatus(PluginCall call) {
        act(call, () -> mesh.node.soundStatus(call.getString("x", ""), call.getString("i", ""), call.getInt("s", 1), call.getString("wv", ""), call.getString("nm", ""), call.getInt("bg", 0)));
    }

    /** Stops the recording and gives it back, without sending: {i, s, wv} ({} = too short). */
    @PluginMethod public void voiceTake(PluginCall call) {
        Object[] v = voice.stop();
        JSObject r = new JSObject();
        if (v != null) { r.put("i", v[0]); r.put("s", v[1]); r.put("wv", v[2]); }
        call.resolve(r);
    }

    @PluginMethod public void heard(PluginCall call) {
        try {
            if (mesh.node != null && !mesh.locked() && Reads.heard(mesh.node, call.getString("k", ""))) mesh.changed();
            call.resolve();
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void file(PluginCall call) {
        act(call, () -> mesh.node.file(call.getString("chat", ""), call.getString("i", ""), call.getString("nm", ""), call.getString("x", "")));
    }

    private void pick(PluginCall call, String type, String back) {
        try {
            startActivityForResult(call, Intent.createChooser(new Intent(Intent.ACTION_GET_CONTENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE), "בחירת קובץ"), back);
        } catch (Exception e) { call.reject("no app"); }
    }

    /** The chosen file, or null (and the call is answered). */
    private Uri picked(PluginCall call, ActivityResult r) {
        if (call == null) return null;
        Uri u = r.getResultCode() == Activity.RESULT_OK && r.getData() != null ? r.getData().getData() : null;
        if (u == null) { call.resolve(new JSObject()); return null; }
        if (!FileOut.allowed(getContext(), u)) { call.reject("bad file"); return null; }
        return u;
    }

    private Uri audio;

    /** A sound file from the phone: {nm, ms} ({} = nothing was chosen). Then cutAudio. */
    @PluginMethod public void pickAudio(PluginCall call) { pick(call, "audio/*", "audioPicked"); }

    @ActivityCallback
    private void audioPicked(PluginCall call, ActivityResult result) {
        Uri u = picked(call, result);
        if (u == null) return;
        audio = u;
        JSObject r = new JSObject();
        r.put("nm", FileOut.nameOf(getContext(), u).replaceFirst("\\.[A-Za-z0-9]{2,4}$", ""));
        r.put("ms", AudioFile.length(getContext(), u));
        call.resolve(r);
    }

    /** Up to a minute from "from" (ms), made small: {i, s, wv}. */
    @PluginMethod public void cutAudio(PluginCall call) {
        final Uri u = audio;
        if (u == null) { call.reject("bad file"); return; }
        final long from = call.getInt("from", 0);
        new Thread(() -> {
            try {
                Object[] v = AudioFile.cut(getContext(), u, from, Node.MAX_MEDIA_B64);
                JSObject r = new JSObject();
                r.put("i", v[0]); r.put("s", v[1]); r.put("wv", v[2]);
                call.resolve(r);
            } catch (Exception | OutOfMemoryError e) { call.reject(e.getMessage() == null ? "bad file" : e.getMessage()); }
        }, "ping-sound").start();
    }

    /** A document: {i, nm, size}. More than 100KB is refused ("file too big"). */
    @PluginMethod public void pickFile(PluginCall call) { pick(call, "*/*", "filePicked"); }

    @ActivityCallback
    private void filePicked(PluginCall call, ActivityResult result) {
        Uri u = picked(call, result);
        if (u == null) return;
        try {
            byte[] b = FileOut.read(getContext(), u, Node.MAX_FILE_B64 / 4 * 3);
            if (b == null) { call.reject("file too big"); return; }
            JSObject r = new JSObject();
            r.put("i", U.b64(b)); r.put("nm", FileOut.nameOf(getContext(), u)); r.put("size", b.length);
            call.resolve(r);
        } catch (Exception e) { call.reject("bad file"); }
    }

    /** Saves a message's sound or document to Downloads/Ping: {k, name}. */
    @PluginMethod public void saveFile(PluginCall call) {
        if (Gallery.needsPermission() && getPermissionState("storage") != PermissionState.GRANTED) { requestPermissionForAlias("storage", call, "saveFileGo"); return; }
        saveFileGo(call);
    }

    @PermissionCallback
    private void saveFileGo(PluginCall call) {
        byte[] b = bytes(call);
        screen(call, b != null && FileOut.save(getContext(), b, call.getString("name", "ping")));
    }

    private byte[] bytes(PluginCall call) {
        String d = mesh.node == null || mesh.locked() ? null : mesh.node.image(call.getString("k", ""));
        return d == null || d.isEmpty() ? null : U.unb64(d);
    }

    @PluginMethod public void openFile(PluginCall call) {
        byte[] b = bytes(call);
        screen(call, b != null && FileOut.open(getActivity(), b, call.getString("name", "ping")));
    }

    // ---------- the phone book and the calendar ----------
    @PluginMethod public void book(PluginCall call) { act(call, () -> Info.book(mesh.node, call.getArray("l"))); }
    @PluginMethod public void event(PluginCall call) { act(call, () -> Info.event(mesh.node, call.getString("d", ""), call.getString("x", ""))); }
    @PluginMethod public void dial(PluginCall call) { screen(call, PhoneBook.dial(getActivity(), call.getString("p", ""))); }
    @PluginMethod public void addContact(PluginCall call) { screen(call, PhoneBook.add(getActivity(), call.getString("n", ""), call.getString("p", ""))); }
    @PluginMethod public void addContacts(PluginCall call) {
        try { screen(call, mesh.node != null && PhoneBook.addAll(getActivity(), Info.view(mesh.node).getJSONArray("book"))); } catch (Exception e) { fail(call, e); }
    }

    // ---------- what the admin manages ----------
    @PluginMethod public void freeze(PluginCall call) { act(call, () -> Frozen.set(mesh.node, call.getString("u", ""), call.getString("to", ""), call.getBoolean("on", true))); }
    @PluginMethod public void wipe(PluginCall call) { act(call, () -> mesh.node.wipe(call.getString("u", ""))); }

    private void premium(PluginCall call, Act a) {
        act(call, () -> {
            if (!mesh.node.amAdmin()) throw new IllegalStateException("not admin");
            a.run();
            mesh.premium(true);
            return null;
        });
    }

    @PluginMethod public void premiumSet(PluginCall call) { premium(call, () -> { mesh.node.premium.set(call.getInt("need", Premium.NEED), call.getObject("ex")); return null; }); }
    @PluginMethod public void premiumMark(PluginCall call) { premium(call, () -> { mesh.node.premium.mark(call.getString("u", ""), call.getInt("how", 0)); return null; }); }
    @PluginMethod public void premiumCancel(PluginCall call) { premium(call, () -> { mesh.node.premium.cancel(call.getString("u", ""), call.getString("by", "")); return null; }); }

    /** From whom a person's hearts came: {from: {giver: how many}}. */
    @PluginMethod public void premiumFrom(PluginCall call) {
        try {
            JSObject r = new JSObject();
            r.put("from", mesh.node == null || !mesh.node.amAdmin() ? new JSONObject() : mesh.node.premium.from(call.getString("u", "")));
            call.resolve(r);
        } catch (Exception e) { fail(call, e); }
    }

    // ---------- a backup file ----------
    /** Saves the account and chats to Downloads/Ping, locked with the password: {ok, name}. */
    @PluginMethod public void backupFile(PluginCall call) {
        if (Gallery.needsPermission() && getPermissionState("storage") != PermissionState.GRANTED) { requestPermissionForAlias("storage", call, "backupFileGo"); return; }
        backupFileGo(call);
    }

    @PermissionCallback
    private void backupFileGo(PluginCall call) { new Thread(() -> writeBackup(call), "ping-backup").start(); } // slow on purpose (the password), so never on the screen's thread

    private void writeBackup(PluginCall call) {
        File f = null;
        try {
            f = mesh.backupFile(call.getString("password", ""));
            String name = "ping-backup-" + Morning.today() + ".ping";
            JSObject r = new JSObject();
            r.put("ok", FileOut.save(getContext(), f, name));
            r.put("name", name);
            call.resolve(r);
        } catch (Exception e) { fail(call, e); } finally { if (f != null) f.delete(); }
    }

    /** Chooses the backup file and goes on from it: {ok}. */
    @PluginMethod public void restoreFile(PluginCall call) { pick(call, "*/*", "backupPicked"); }

    @ActivityCallback
    private void backupPicked(PluginCall call, ActivityResult result) {
        Uri u = picked(call, result);
        if (u == null) return;
        new Thread(() -> {
            try (InputStream in = getContext().getContentResolver().openInputStream(u)) {
                mesh.fromFile(in, call.getString("password", ""));
                screen(call, true);
            } catch (Exception e) { fail(call, e); }
        }, "ping-restore").start();
    }

    // ---------- a shared phone ----------
    private void shared(PluginCall call, java.util.concurrent.Callable<?> c) {
        try { mesh.accounts(c); call.resolve(js(mesh.state())); } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void sharedOn(PluginCall call) { shared(call, () -> { mesh.shared().start(call.getString("code", "")); return null; }); }
    @PluginMethod public void sharedOff(PluginCall call) { shared(call, () -> { mesh.shared().end(); return null; }); }
    @PluginMethod public void accountOpen(PluginCall call) { shared(call, () -> { mesh.shared().enter(call.getString("id", ""), call.getString("code", "")); return null; }); }
    @PluginMethod public void accountLock(PluginCall call) { shared(call, () -> { mesh.shared().lock(); return null; }); }
    @PluginMethod public void accountAdd(PluginCall call) { shared(call, () -> { mesh.shared().add(call.getString("name", ""), call.getString("shiur", ""), call.getString("code", "")); return null; }); }
    @PluginMethod public void accountAddOld(PluginCall call) { shared(call, () -> { mesh.shared().addOld(call.getString("password", ""), call.getString("code", "")); return null; }); }
    @PluginMethod public void accountCode(PluginCall call) { shared(call, () -> { mesh.shared().changeCode(call.getString("code", "")); return null; }); }
    @PluginMethod public void accountRemove(PluginCall call) { shared(call, () -> { mesh.shared().removeMine(); return null; }); }
}
