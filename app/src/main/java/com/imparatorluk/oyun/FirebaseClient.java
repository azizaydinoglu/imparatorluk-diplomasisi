package com.imparatorluk.oyun;

import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Android 5.0+ (E-Tab 5 Lollipop) uyumlu hafif Firebase Realtime Database REST istemcisi.
 */
public class FirebaseClient {
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private final OkHttpClient httpClient;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private final String baseUrl;

    public interface DataCallback {
        void onSuccess(String jsonBody);
        void onError(String message);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(String message);
    }

    public FirebaseClient(String baseUrl) {
        String u = baseUrl != null ? baseUrl.trim() : "";
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        this.baseUrl = u;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .writeTimeout(8, TimeUnit.SECONDS)
                .build();
        this.executor = Executors.newFixedThreadPool(3);
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    private String buildUrl(String path) {
        String p = path.startsWith("/") ? path.substring(1) : path;
        return baseUrl + "/" + p + ".json";
    }

    public void get(final String path, final DataCallback cb) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                Request req = new Request.Builder().url(buildUrl(path)).get().build();
                try (Response resp = httpClient.newCall(req).execute()) {
                    if (!resp.isSuccessful()) {
                        postError(cb, "HTTP " + resp.code());
                        return;
                    }
                    final String body = resp.body() != null ? resp.body().string() : "null";
                    mainHandler.post(new Runnable() {
                        @Override public void run() { if (cb != null) cb.onSuccess(body); }
                    });
                } catch (IOException e) {
                    postError(cb, friendlyError(e));
                }
            }
        });
    }

    public void put(final String path, final String jsonBody, final SimpleCallback cb) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                RequestBody body = RequestBody.create(JSON, jsonBody);
                Request req = new Request.Builder().url(buildUrl(path)).put(body).build();
                try (Response resp = httpClient.newCall(req).execute()) {
                    if (!resp.isSuccessful()) {
                        postSimpleError(cb, "HTTP " + resp.code());
                        return;
                    }
                    postSimpleSuccess(cb);
                } catch (IOException e) {
                    postSimpleError(cb, friendlyError(e));
                }
            }
        });
    }

    public void delete(final String path, final SimpleCallback cb) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                Request req = new Request.Builder().url(buildUrl(path)).delete().build();
                try (Response resp = httpClient.newCall(req).execute()) {
                    if (!resp.isSuccessful()) {
                        postSimpleError(cb, "HTTP " + resp.code());
                        return;
                    }
                    postSimpleSuccess(cb);
                } catch (IOException e) {
                    postSimpleError(cb, friendlyError(e));
                }
            }
        });
    }

    private String friendlyError(IOException e) {
        String m = e.getMessage();
        if (m == null) return "Bağlantı hatası";
        if (m.contains("SSL") || m.contains("CertPath")) return "SSL hatası (Tabletin tarih/saatini kontrol edin!)";
        return m;
    }

    private void postError(final DataCallback cb, final String msg) {
        mainHandler.post(new Runnable() {
            @Override public void run() { if (cb != null) cb.onError(msg); }
        });
    }

    private void postSimpleSuccess(final SimpleCallback cb) {
        mainHandler.post(new Runnable() {
            @Override public void run() { if (cb != null) cb.onSuccess(); }
        });
    }

    private void postSimpleError(final SimpleCallback cb, final String msg) {
        mainHandler.post(new Runnable() {
            @Override public void run() { if (cb != null) cb.onError(msg); }
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
