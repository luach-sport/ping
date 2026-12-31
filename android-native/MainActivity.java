package com.luachsport.ping;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

/** The app's screen (the web app inside). Knows whether it is visible, so alerts only show when it isn't. */
public class MainActivity extends BridgeActivity {
    static volatile boolean visible = false;
    /** The chat a notification asked to open (the screen takes it with MeshPlugin.takeChat). */
    static volatile String pendingChat = null;
    /** A picture or text another app shared into Ping (the screen takes it with MeshPlugin.takeShared). */
    static volatile String sharedImage = null, sharedText = null;

    private void takeIntent(android.content.Intent i) {
        String chat = i == null ? null : i.getStringExtra(Alerts.EXTRA_CHAT);
        if (chat != null) pendingChat = chat;
        if (i != null && android.content.Intent.ACTION_SEND.equals(i.getAction())) {
            String type = i.getType() == null ? "" : i.getType();
            String text = i.getStringExtra(android.content.Intent.EXTRA_TEXT);
            sharedText = text == null ? null : text.length() > Node.MAX_TEXT ? text.substring(0, Node.MAX_TEXT) : text;
            sharedImage = null;
            if (type.startsWith("image/")) {
                @SuppressWarnings("deprecation")
                android.net.Uri u = i.getParcelableExtra(android.content.Intent.EXTRA_STREAM);
                // only pictures another app offers (content://), never a path into Ping's own files
                if (u != null && "content".equals(u.getScheme()) && !String.valueOf(u.getAuthority()).startsWith(getPackageName())) {
                    final android.net.Uri uri = u;
                    sharedImage = "";  // being read
                    new Thread(() -> sharedImage = Gallery.read(getApplicationContext(), uri)).start(); // null = couldn't read it
                }
            }
            i.setAction(null); // once
        }
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        takeIntent(intent);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(MeshPlugin.class);
        super.onCreate(savedInstanceState);
        takeIntent(getIntent());
    }

    @Override
    public void onStart() {
        super.onStart();
        visible = true;
        Mesh.get(this).lockSoon(false);
        Mesh.get(this).wake(); // the search stops resting at once
    }

    @Override
    public void onStop() {
        super.onStop();
        visible = false;
        Mesh.get(this).lockSoon(true);
    }
}
