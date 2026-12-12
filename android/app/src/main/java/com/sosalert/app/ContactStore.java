package com.sosalert.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Saves up to 10 emergency contacts and the SOS message on the phone (no internet, no account). */
public class ContactStore {

    public static final int MAX_CONTACTS = 10;
    public static final String DEFAULT_MESSAGE = "I need help! This is an emergency.";

    private static final String PREFS = "sos_prefs";
    private static final String KEY_CONTACTS = "contacts";
    private static final String KEY_MESSAGE = "message";

    public static class Contact {
        public final String name;
        public final String number;

        public Contact(String name, String number) {
            this.name = name;
            this.number = number;
        }

        public String label() {
            return (name == null || name.length() == 0) ? number : name;
        }
    }

    private final SharedPreferences prefs;

    public ContactStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<Contact> getContacts() {
        List<Contact> list = new ArrayList<Contact>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_CONTACTS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new Contact(o.optString("name", ""), o.optString("number", "")));
            }
        } catch (JSONException e) {
            // Corrupt data: start with an empty list.
        }
        return list;
    }

    private void save(List<Contact> list) {
        JSONArray arr = new JSONArray();
        try {
            for (Contact c : list) {
                JSONObject o = new JSONObject();
                o.put("name", c.name);
                o.put("number", c.number);
                arr.put(o);
            }
        } catch (JSONException e) {
            return;
        }
        prefs.edit().putString(KEY_CONTACTS, arr.toString()).apply();
    }

    /** Returns null on success, or a short reason why the contact was not added. */
    public String add(String name, String number) {
        String clean = cleanNumber(number);
        if (clean.replace("+", "").length() < 3) {
            return "Please enter a valid phone number.";
        }
        List<Contact> list = getContacts();
        if (list.size() >= MAX_CONTACTS) {
            return "You can save up to " + MAX_CONTACTS + " contacts.";
        }
        for (Contact c : list) {
            if (cleanNumber(c.number).equals(clean)) {
                return "This number is already saved.";
            }
        }
        list.add(new Contact(name == null ? "" : name.trim(), clean));
        save(list);
        return null;
    }

    public void remove(int index) {
        List<Contact> list = getContacts();
        if (index >= 0 && index < list.size()) {
            list.remove(index);
            save(list);
        }
    }

    public String getMessage() {
        return prefs.getString(KEY_MESSAGE, DEFAULT_MESSAGE);
    }

    public void setMessage(String message) {
        prefs.edit().putString(KEY_MESSAGE, message).apply();
    }

    /** Keeps digits and a leading +, drops spaces, dashes and brackets. */
    public static String cleanNumber(String number) {
        if (number == null) return "";
        StringBuilder sb = new StringBuilder();
        String t = number.trim();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (Character.isDigit(ch)) {
                sb.append(ch);
            } else if (ch == '+' && sb.length() == 0) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
}
