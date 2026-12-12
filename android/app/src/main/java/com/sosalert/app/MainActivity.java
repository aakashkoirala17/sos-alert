package com.sosalert.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.telephony.SmsManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_PERMISSIONS = 1;
    private static final int REQ_PICK_CONTACT = 2;

    /** How long to wait for a fresh GPS fix before sending with the last known location. */
    private static final long FIX_TIMEOUT_MS = 20000;
    /** After sending without a fresh fix, keep looking this long and send an update when found. */
    private static final long FOLLOW_UP_WINDOW_MS = 180000;
    /** A saved location newer than this is good enough to send straight away. */
    private static final long FRESH_AGE_MS = 60000;
    private static final int COUNTDOWN_SECONDS = 5;

    private static final String[] PERMISSIONS = {
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    private ContactStore store;
    private LocationManager locationManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextView statusText;
    private TextView contactsTitle;
    private LinearLayout contactsList;
    private Button sosButton;
    private Button addButton;
    private Button pickButton;
    private EditText messageEdit;

    private boolean sosAfterPermissions;
    private boolean sosInProgress;
    private boolean initialSent;
    private boolean checkingLocation;
    private int requestCode = 100;

    private AlertDialog countdownDialog;
    private CountDownTimer countdownTimer;

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        store = new ContactStore(this);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        statusText = (TextView) findViewById(R.id.status_text);
        contactsTitle = (TextView) findViewById(R.id.contacts_title);
        contactsList = (LinearLayout) findViewById(R.id.contacts_list);
        sosButton = (Button) findViewById(R.id.sos_button);
        addButton = (Button) findViewById(R.id.add_button);
        pickButton = (Button) findViewById(R.id.pick_button);
        messageEdit = (EditText) findViewById(R.id.message_edit);

        sosButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onSosPressed();
            }
        });
        addButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddDialog();
            }
        });
        pickButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickFromPhone();
            }
        });
        findViewById(R.id.check_location_button).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkLocation();
            }
        });

        messageEdit.setText(store.getMessage());
        messageEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                store.setMessage(s.toString());
            }
        });

        refreshContacts();

        // Ask for permissions on first open, so SOS is ready before an emergency.
        if (!hasAllPermissions()) {
            requestAllPermissions();
        }
    }

    @Override
    protected void onDestroy() {
        stopLocationUpdates();
        handler.removeCallbacksAndMessages(null);
        if (countdownTimer != null) countdownTimer.cancel();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- contacts

    private void refreshContacts() {
        List<ContactStore.Contact> contacts = store.getContacts();
        contactsTitle.setText(getString(R.string.contacts_title) + " (" + contacts.size() + "/"
                + ContactStore.MAX_CONTACTS + ")");
        contactsList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        if (contacts.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.no_contacts);
            empty.setPadding(0, 8, 0, 8);
            contactsList.addView(empty);
        }

        for (int i = 0; i < contacts.size(); i++) {
            final int index = i;
            final ContactStore.Contact c = contacts.get(i);
            View row = inflater.inflate(R.layout.item_contact, contactsList, false);
            ((TextView) row.findViewById(R.id.contact_name)).setText((i + 1) + ". " + c.label());
            ((TextView) row.findViewById(R.id.contact_number)).setText(c.number);
            row.findViewById(R.id.remove_button).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setMessage("Remove " + c.label() + " from your emergency contacts?")
                            .setPositiveButton("Remove", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int which) {
                                    store.remove(index);
                                    refreshContacts();
                                }
                            })
                            .setNegativeButton("Keep", null)
                            .show();
                }
            });
            contactsList.addView(row);
        }

        boolean full = contacts.size() >= ContactStore.MAX_CONTACTS;
        addButton.setEnabled(!full);
        pickButton.setEnabled(!full);
    }

    private void showAddDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        final EditText name = new EditText(this);
        name.setHint("Name (optional)");
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        box.addView(name);

        final EditText number = new EditText(this);
        number.setHint("Phone number, e.g. 98XXXXXXXX");
        number.setInputType(InputType.TYPE_CLASS_PHONE);
        box.addView(number);

        new AlertDialog.Builder(this)
                .setTitle("Add emergency contact")
                .setView(box)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        addContact(name.getText().toString(), number.getText().toString());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addContact(String name, String number) {
        String error = store.add(name, number);
        if (error != null) {
            toast(error);
        } else {
            refreshContacts();
        }
    }

    private void pickFromPhone() {
        // ACTION_PICK gives access to the one picked contact, so no contacts permission is needed.
        Intent intent = new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
        try {
            startActivityForResult(intent, REQ_PICK_CONTACT);
        } catch (Exception e) {
            toast("No contacts app found. Please type the number instead.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQ_PICK_CONTACT || result != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, new String[]{
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                addContact(cursor.getString(0), cursor.getString(1));
            }
        } catch (Exception e) {
            toast("Could not read that contact. Please type the number instead.");
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    // ---------------------------------------------------------------- permissions

    private boolean has(String permission) {
        if (Build.VERSION.SDK_INT < 23) return true;
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasAllPermissions() {
        return has(Manifest.permission.SEND_SMS) && has(Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private void requestAllPermissions() {
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(PERMISSIONS, REQ_PERMISSIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != REQ_PERMISSIONS) return;

        if (!has(Manifest.permission.SEND_SMS)) {
            setStatus("SMS permission is off, so SOS cannot be sent. Allow it in Settings > Apps > "
                    + getString(R.string.app_name) + " > Permissions.");
            sosAfterPermissions = false;
            return;
        }
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            setStatus("Location permission is off. SOS will be sent without your GPS location.");
        } else if (!sosInProgress) {
            setStatus(getString(R.string.offline_note));
        }
        if (sosAfterPermissions) {
            sosAfterPermissions = false;
            startCountdown();
        }
    }

    // ---------------------------------------------------------------- SOS flow

    private void onSosPressed() {
        if (sosInProgress) {
            toast("SOS is already being sent.");
            return;
        }
        if (store.getContacts().isEmpty()) {
            toast("Add at least one emergency contact first.");
            showAddDialog();
            return;
        }
        if (!has(Manifest.permission.SEND_SMS)) {
            sosAfterPermissions = true;
            requestAllPermissions();
            return;
        }
        startCountdown();
    }

    private void startCountdown() {
        countdownDialog = new AlertDialog.Builder(this)
                .setTitle("Sending SOS")
                .setMessage("Sending in " + COUNTDOWN_SECONDS + " seconds…")
                .setCancelable(false)
                .setPositiveButton("Send now", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (countdownTimer != null) countdownTimer.cancel();
                        sendSos();
                    }
                })
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (countdownTimer != null) countdownTimer.cancel();
                        toast("SOS cancelled");
                    }
                })
                .create();
        countdownDialog.show();

        countdownTimer = new CountDownTimer(COUNTDOWN_SECONDS * 1000L, 250) {
            @Override
            public void onTick(long millisLeft) {
                long secs = (millisLeft + 999) / 1000;
                if (countdownDialog.isShowing()) {
                    countdownDialog.setMessage("Sending in " + secs + " seconds…");
                }
            }

            @Override
            public void onFinish() {
                if (countdownDialog.isShowing()) {
                    countdownDialog.dismiss();
                    sendSos();
                }
            }
        }.start();
    }

    private void sendSos() {
        sosInProgress = true;
        initialSent = false;
        sosButton.setEnabled(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        boolean locationAllowed = has(Manifest.permission.ACCESS_FINE_LOCATION);
        Location last = locationAllowed ? bestLastKnownLocation() : null;

        // 1. A very recent location is already saved: send at once.
        if (last != null && ageMs(last) < FRESH_AGE_MS && (!last.hasAccuracy() || last.getAccuracy() <= 100)) {
            sendToAll(buildMessage(last, false, false, false));
            finishSos("SOS sent with your location. " + linkFor(last));
            return;
        }

        boolean gpsOn = false;
        try {
            gpsOn = locationAllowed && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        } catch (Exception ignored) {
        }

        // 2. GPS is off or not allowed: do not wait, send what we have.
        if (!gpsOn) {
            sendToAll(buildMessage(last, false, true, false));
            finishSos(last == null
                    ? "SOS sent without location (GPS is off or not allowed)."
                    : "SOS sent with your last known location. GPS is off.");
            if (locationAllowed) offerToTurnOnGps();
            return;
        }

        // 3. Wait for a fresh GPS fix, but never longer than FIX_TIMEOUT_MS.
        setStatus("Getting your GPS location… The SOS goes out within "
                + (FIX_TIMEOUT_MS / 1000) + " seconds either way.");
        startLocationUpdates();
        handler.postDelayed(fixTimeout, FIX_TIMEOUT_MS);
        handler.postDelayed(followUpTimeout, FIX_TIMEOUT_MS + FOLLOW_UP_WINDOW_MS);
    }

    private final Runnable fixTimeout = new Runnable() {
        @Override
        public void run() {
            if (!sosInProgress || initialSent) return;
            Location last = bestLastKnownLocation();
            sendToAll(buildMessage(last, false, true, true));
            initialSent = true;
            setStatus((last == null ? "SOS sent without location." : "SOS sent with your last known location.")
                    + " Still looking for GPS; your contacts will get an update when it is found. "
                    + "Stay on this screen and near open sky if you can.");
        }
    };

    private final Runnable followUpTimeout = new Runnable() {
        @Override
        public void run() {
            if (!sosInProgress) return;
            finishSos("SOS was sent, but GPS could not find you. Move to open sky and press SOS again "
                    + "to send your exact location.");
        }
    };

    private final LocationListener sosListener = new LocationListener() {
        @Override
        public void onLocationChanged(Location location) {
            if (!sosInProgress || location == null) return;
            if (!initialSent) {
                sendToAll(buildMessage(location, false, false, false));
                finishSos("SOS sent with your GPS location. " + linkFor(location));
            } else {
                sendToAll(buildMessage(location, true, false, false));
                finishSos("Your exact GPS location was sent as an update. " + linkFor(location));
            }
        }

        @Override
        public void onStatusChanged(String provider, int status, Bundle extras) {
        }

        @Override
        public void onProviderEnabled(String provider) {
        }

        @Override
        public void onProviderDisabled(String provider) {
        }
    };

    private void finishSos(String status) {
        sosInProgress = false;
        initialSent = true;
        handler.removeCallbacks(fixTimeout);
        handler.removeCallbacks(followUpTimeout);
        stopLocationUpdates();
        sosButton.setEnabled(true);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setStatus(status);
    }

    private void offerToTurnOnGps() {
        new AlertDialog.Builder(this)
                .setTitle("Location is off")
                .setMessage("Turn on Location, then press SOS again to send your exact position. "
                        + "GPS works without internet.")
                .setPositiveButton("Open settings", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        try {
                            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                        } catch (Exception ignored) {
                        }
                    }
                })
                .setNegativeButton("Not now", null)
                .show();
    }

    // ---------------------------------------------------------------- SMS

    private void sendToAll(String text) {
        List<ContactStore.Contact> contacts = store.getContacts();
        SmsManager sms = SmsManager.getDefault();
        ArrayList<String> parts = sms.divideMessage(text);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;

        int failed = 0;
        for (ContactStore.Contact c : contacts) {
            ArrayList<PendingIntent> sentIntents = new ArrayList<PendingIntent>();
            for (int p = 0; p < parts.size(); p++) {
                Intent i = new Intent(this, SmsResultReceiver.class);
                i.setAction(SmsResultReceiver.ACTION_SENT);
                i.putExtra(SmsResultReceiver.EXTRA_LABEL, c.label());
                i.putExtra(SmsResultReceiver.EXTRA_LAST_PART, p == parts.size() - 1);
                sentIntents.add(PendingIntent.getBroadcast(this, requestCode++, i, flags));
            }
            try {
                if (parts.size() > 1) {
                    sms.sendMultipartTextMessage(c.number, null, parts, sentIntents, null);
                } else {
                    sms.sendTextMessage(c.number, null, text, sentIntents.get(0), null);
                }
            } catch (Exception e) {
                failed++;
            }
        }
        if (failed > 0) {
            toast("Could not start sending to " + failed + " contact(s). Check your SIM and SMS settings.");
        } else {
            toast("Sending SOS to " + contacts.size() + " contact(s)…");
        }
    }

    private String buildMessage(Location loc, boolean update, boolean maybeOld, boolean stillLooking) {
        String custom = store.getMessage().trim();
        if (custom.length() == 0) custom = ContactStore.DEFAULT_MESSAGE;

        StringBuilder sb = new StringBuilder();
        if (update) {
            sb.append("SOS UPDATE - my exact location");
        } else {
            sb.append("SOS! ").append(custom).append("\n");
            if (loc == null) {
                sb.append(stillLooking
                        ? "Location not found yet. I will send it when GPS finds me."
                        : "My location is not available right now.");
                return sb.toString();
            }
            sb.append(maybeOld ? "My last known location" : "My location");
        }
        sb.append(" (").append(timeOf(loc));
        // Plain GSM characters only, so the SMS stays cheap and readable on any phone.
        if (loc.hasAccuracy()) sb.append(", within ").append(Math.round(loc.getAccuracy())).append("m");
        sb.append("):\n").append(linkFor(loc)).append("\n");
        sb.append("Lat/Long: ").append(fmt(loc.getLatitude())).append(",").append(fmt(loc.getLongitude()));
        return sb.toString();
    }

    // ---------------------------------------------------------------- location

    private void startLocationUpdates() {
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0,
                    sosListener, Looper.getMainLooper());
        } catch (SecurityException e) {
            setStatus("Location permission is off.");
        } catch (Exception e) {
            setStatus("This phone has no GPS available.");
        }
    }

    private void stopLocationUpdates() {
        try {
            locationManager.removeUpdates(sosListener);
            locationManager.removeUpdates(checkListener);
        } catch (Exception ignored) {
        }
        checkingLocation = false;
    }

    /** Newest location the phone already has saved (GPS, network or passive). No internet used. */
    private Location bestLastKnownLocation() {
        Location best = null;
        List<String> providers;
        try {
            providers = locationManager.getAllProviders();
        } catch (Exception e) {
            return null;
        }
        for (String provider : providers) {
            try {
                Location l = locationManager.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) {
                    best = l;
                }
            } catch (Exception ignored) {
                // Provider not available or not allowed: try the next one.
            }
        }
        return best;
    }

    // "Check my GPS location" lets the user test GPS without sending any SMS.
    private final LocationListener checkListener = new LocationListener() {
        @Override
        public void onLocationChanged(Location location) {
            if (!checkingLocation || location == null) return;
            checkingLocation = false;
            handler.removeCallbacks(checkTimeout);
            try {
                locationManager.removeUpdates(this);
            } catch (Exception ignored) {
            }
            setStatus("GPS is working. You are at " + fmt(location.getLatitude()) + ", "
                    + fmt(location.getLongitude())
                    + (location.hasAccuracy() ? " (±" + Math.round(location.getAccuracy()) + "m)" : "")
                    + ".\n" + linkFor(location) + "\nNo SMS was sent.");
        }

        @Override
        public void onStatusChanged(String provider, int status, Bundle extras) {
        }

        @Override
        public void onProviderEnabled(String provider) {
        }

        @Override
        public void onProviderDisabled(String provider) {
        }
    };

    private final Runnable checkTimeout = new Runnable() {
        @Override
        public void run() {
            if (!checkingLocation) return;
            checkingLocation = false;
            try {
                locationManager.removeUpdates(checkListener);
            } catch (Exception ignored) {
            }
            Location last = bestLastKnownLocation();
            setStatus("No fresh GPS fix yet. Try near a window or outdoors."
                    + (last == null ? "" : "\nLast known location (" + timeOf(last) + "): " + linkFor(last)));
        }
    };

    private void checkLocation() {
        if (sosInProgress || checkingLocation) return;
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestAllPermissions();
            return;
        }
        boolean gpsOn = false;
        try {
            gpsOn = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        } catch (Exception ignored) {
        }
        if (!gpsOn) {
            offerToTurnOnGps();
            return;
        }
        checkingLocation = true;
        setStatus("Looking for GPS… (no SMS will be sent)");
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0,
                    checkListener, Looper.getMainLooper());
            handler.postDelayed(checkTimeout, 45000);
        } catch (Exception e) {
            checkingLocation = false;
            setStatus("Could not start GPS on this phone.");
        }
    }

    // ---------------------------------------------------------------- helpers

    private static long ageMs(Location l) {
        return System.currentTimeMillis() - l.getTime();
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.6f", v);
    }

    private static String linkFor(Location l) {
        return "https://maps.google.com/?q=" + fmt(l.getLatitude()) + "," + fmt(l.getLongitude());
    }

    private static String timeOf(Location l) {
        return new SimpleDateFormat("d MMM HH:mm", Locale.US).format(new Date(l.getTime()));
    }

    private void setStatus(String text) {
        statusText.setText(text);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
