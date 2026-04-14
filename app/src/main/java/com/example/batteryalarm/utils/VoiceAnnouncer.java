package com.example.batteryalarm.utils;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.os.Build;
import android.util.Log;
import java.util.HashMap;
import java.util.Locale;
import java.util.Set;

public class VoiceAnnouncer {

    private static final String TAG = "VoiceAnnouncer";
    private static VoiceAnnouncer instance;
    private TextToSpeech textToSpeech;
    private Context context;
    private boolean isInitialized = false;
    private boolean isPreparing = false;
    private OnVoiceReadyListener readyListener;

    public interface OnVoiceReadyListener {
        void onReady();
    }

    private VoiceAnnouncer(Context context) {
        this.context = context.getApplicationContext();
        initTextToSpeech();
    }

    public static synchronized VoiceAnnouncer getInstance(Context context) {
        if (instance == null) {
            instance = new VoiceAnnouncer(context);
        }
        return instance;
    }

    private void initTextToSpeech() {
        if (isPreparing) return;
        isPreparing = true;

        textToSpeech = new TextToSpeech(context, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = textToSpeech.setLanguage(Locale.US);
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.w(TAG, "English US not supported, trying default");
                    result = textToSpeech.setLanguage(Locale.ENGLISH);
                }

                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.e(TAG, "English language not supported");
                    isInitialized = false;
                } else {
                    // Set speech rate and pitch for natural sounding voice
                    textToSpeech.setSpeechRate(0.95f);
                    textToSpeech.setPitch(1.0f);

                    // Try to set a high-quality voice if available
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        try {
                            Set<Voice> voices = textToSpeech.getVoices();
                            if (voices != null) {
                                for (Voice voice : voices) {
                                    if (voice.getName().toLowerCase().contains("en-us") &&
                                            !voice.getName().toLowerCase().contains("xpf")) {
                                        textToSpeech.setVoice(voice);
                                        Log.d(TAG, "Voice set to: " + voice.getName());
                                        break;
                                    }
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error setting voice: " + e.getMessage());
                        }
                    }

                    isInitialized = true;
                    Log.d(TAG, "TextToSpeech initialized successfully");

                    if (readyListener != null) {
                        readyListener.onReady();
                    }
                }
            } else {
                Log.e(TAG, "TextToSpeech initialization failed with status: " + status);
                isInitialized = false;
            }
            isPreparing = false;
        });
    }

    public void setOnReadyListener(OnVoiceReadyListener listener) {
        this.readyListener = listener;
        if (isInitialized && listener != null) {
            listener.onReady();
        }
    }

    public void announce(String text) {
        if (text == null || text.isEmpty()) {
            Log.w(TAG, "Empty text to announce");
            return;
        }

        if (!isInitialized) {
            Log.w(TAG, "TTS not initialized, trying to reinitialize");
            reinitialize();
            // Queue the announcement for later
            if (!isInitialized) {
                Log.e(TAG, "Cannot announce: TTS not ready");
                return;
            }
        }

        try {
            // Stop any ongoing speech
            if (textToSpeech != null) {
                textToSpeech.stop();
            }

            // Use QUEUE_FLUSH to clear previous messages
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, "utterance_" + System.currentTimeMillis());
            } else {
                HashMap<String, String> params = new HashMap<>();
                params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "utterance_" + System.currentTimeMillis());
                textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, params);
            }
            Log.d(TAG, "Announcing: " + text);
        } catch (Exception e) {
            Log.e(TAG, "Error during announce: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void reinitialize() {
        if (textToSpeech != null) {
            textToSpeech.shutdown();
            textToSpeech = null;
        }
        isInitialized = false;
        isPreparing = false;
        initTextToSpeech();
    }

    public void announceLowBattery(int level, boolean isCharging) {
        String message;
        if (isCharging) {
            message = "Warning! Battery level is " + level + " percent. Please charge your device.";
        } else {
            message = "Critical! Battery level is " + level + " percent. Device needs charging immediately.";
        }
        announce(message);
    }

    public void announceFullBattery(int level) {
        String message = "Battery full! Level " + level + " percent. You can unplug your charger.";
        announce(message);
    }

    public void announceLevel50() {
        announce("Battery level is 50 percent. Half charge remaining.");
    }

    public void announceLevel75() {
        announce("Battery level is 75 percent. Good charge remaining.");
    }

    public void announceLevel90() {
        announce("Battery level is 90 percent. Almost full.");
    }

    public void shutdown() {
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
        }
        isInitialized = false;
        isPreparing = false;
        instance = null;
    }

    public boolean isAvailable() {
        return isInitialized && textToSpeech != null;
    }
}