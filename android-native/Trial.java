package com.luachsport.ping;

/**
 * A trial build (scripts/patch-android.sh turns this on when PING_TRIAL=1): it installs over the published version,
 * but it is never given to other phones, so a version that wasn't published can't spread over Bluetooth.
 */
final class Trial {
    private Trial() { }

    static final boolean ON = false;
}
