package com.sosalert.app;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/** Tells the user, contact by contact, whether the phone managed to send the SOS text. */
public class SmsResultReceiver extends BroadcastReceiver {

    public static final String ACTION_SENT = "com.sosalert.app.SMS_SENT";
    public static final String EXTRA_LABEL = "label";
    public static final String EXTRA_LAST_PART = "last_part";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!ACTION_SENT.equals(intent.getAction())) return;
        // A long SOS can be split into several SMS parts; report once per contact.
        if (!intent.getBooleanExtra(EXTRA_LAST_PART, true)) return;

        String label = intent.getStringExtra(EXTRA_LABEL);
        String text;
        if (getResultCode() == Activity.RESULT_OK) {
            text = "SOS sent to " + label;
        } else {
            text = "Could not send SOS to " + label + ". Check mobile signal and SMS balance.";
        }
        Toast.makeText(context, text, Toast.LENGTH_LONG).show();
    }
}
