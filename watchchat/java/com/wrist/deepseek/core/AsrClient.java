package com.wrist.deepseek.core;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * ASR client. The default is DeepSeek's official /v1/tools/asr endpoint;
 * OpenAI-compatible providers remain available as presets.
 */
public class AsrClient {
    private static final int OFFICIAL_CHUNK_SECONDS = 110;
    private static final int OFFICIAL_SAMPLE_RATE = 16000;
    private static final int OFFICIAL_MAX_BYTES = 8 * 1024 * 1024;

    public interface Callback {
        void onResult(String text);

        void onError(String message);
    }

    public void transcribe(Settings settings, byte[] wav, Callback callback) {
        if (settings.isDeepSeekAsr()) {
            transcribeOfficial(settings, wav, callback);
        } else {
            transcribeCompatible(settings, wav, callback);
        }
    }

    private void transcribeOfficial(Settings settings, byte[] wav, Callback callback) {
        String key = settings.getDeepSeekKey();
        if (TextUtils.isEmpty(key)) {
            callback.onError("请先填写 DeepSeek API Key");
            return;
        }
        try {
            List<byte[]> chunks = splitWav(wav);
            if (chunks.isEmpty()) {
                callback.onError("没有可识别的音频");
                return;
            }
            StringBuilder all = new StringBuilder();
            for (byte[] chunk : chunks) {
                String text = requestOfficial(settings.getAsrEndpoint(), key, chunk);
                if (!TextUtils.isEmpty(text)) {
                    if (all.length() > 0) all.append(' ');
                    all.append(text.trim());
                }
            }
            String result = clean(all.toString());
            if (TextUtils.isEmpty(result)) {
                callback.onError("没有听清，再说一次吧");
            } else {
                callback.onResult(result);
            }
        } catch (Throwable t) {
            callback.onError(t instanceof AsrException
                    ? t.getMessage() : DeepSeekClient.networkMessage(t));
        }
    }

    private String requestOfficial(String endpoint, String key, byte[] wav) throws Exception {
        String boundary = "----DSW" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = multipartFile(boundary, wav);
        HttpURLConnection c = null;
        try {
            c = Http.open(endpoint, 15000, 180000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(body.length);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Authorization", "Bearer " + key);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body);
                os.flush();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String raw = Http.readAll(in);
            if (code != 200) {
                throw new AsrException(asrError(code, raw));
            }
            String text = parseText(raw);
            if (TextUtils.isEmpty(text)) throw new AsrException("没有听清，再说一次吧");
            return text;
        } finally {
            if (c != null) {
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void transcribeCompatible(Settings settings, byte[] wav, Callback callback) {
        String endpoint = settings.getAsrEndpoint();
        String key = settings.getAsrKey();
        if (TextUtils.isEmpty(endpoint)) {
            callback.onError("还没有配置语音识别服务");
            return;
        }
        HttpURLConnection c = null;
        try {
            String boundary = "----DSW" + UUID.randomUUID().toString().replace("-", "");
            byte[] body = multipart(boundary, settings.getAsrModel(), wav);

            c = Http.open(endpoint, 15000, 180000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(body.length);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            c.setRequestProperty("Accept", "application/json");
            if (!TextUtils.isEmpty(key)) {
                c.setRequestProperty("Authorization", "Bearer " + key);
            }
            try (OutputStream os = c.getOutputStream()) {
                os.write(body);
                os.flush();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String raw = Http.readAll(in);
            if (code != 200) {
                callback.onError(asrError(code, raw));
                return;
            }
            String text = parseText(raw);
            if (TextUtils.isEmpty(text)) {
                callback.onError("没有听清，再说一次吧");
                return;
            }
            callback.onResult(text);
        } catch (Throwable t) {
            callback.onError(DeepSeekClient.networkMessage(t));
        } finally {
            if (c != null) {
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** Split 16 kHz mono PCM WAV into <120 s official-API chunks. */
    private static List<byte[]> splitWav(byte[] wav) {
        List<byte[]> out = new ArrayList<>();
        if (wav == null || wav.length <= 44) return out;
        int data = findDataOffset(wav);
        if (data < 44 || data >= wav.length) data = 44;
        int max = Math.min(OFFICIAL_MAX_BYTES - data,
                OFFICIAL_SAMPLE_RATE * 2 * OFFICIAL_CHUNK_SECONDS);
        if (max <= 0) return out;
        int dataLen = wav.length - data;
        if (dataLen <= max) {
            out.add(wav);
            return out;
        }
        int dataSizeOffset = Math.max(0, data - 4);
        for (int off = 0; off < dataLen; off += max) {
            int len = Math.min(max, dataLen - off);
            byte[] chunk = new byte[data + len];
            System.arraycopy(wav, 0, chunk, 0, data);
            System.arraycopy(wav, data + off, chunk, data, len);
            writeIntLE(chunk, 4, chunk.length - 8);
            if (dataSizeOffset + 4 <= chunk.length) {
                writeIntLE(chunk, dataSizeOffset, len);
            }
            out.add(chunk);
        }
        return out;
    }

    private static int findDataOffset(byte[] wav) {
        for (int i = 12; i + 4 <= wav.length; i++) {
            if (wav[i] == 'd' && wav[i + 1] == 'a' && wav[i + 2] == 't'
                    && wav[i + 3] == 'a') return i + 8;
        }
        return 44;
    }

    private static void writeIntLE(byte[] b, int p, int v) {
        if (p + 4 > b.length) return;
        b[p] = (byte) (v & 0xff);
        b[p + 1] = (byte) ((v >> 8) & 0xff);
        b[p + 2] = (byte) ((v >> 16) & 0xff);
        b[p + 3] = (byte) ((v >> 24) & 0xff);
    }

    private static byte[] multipartFile(String boundary, byte[] wav) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(wav.length + 512);
        write(out, "--" + boundary + "\r\n");
        write(out, "Content-Disposition: form-data; name=\"file\"; filename=\"voice.wav\"\r\n");
        write(out, "Content-Type: audio/wav\r\n\r\n");
        out.write(wav);
        write(out, "\r\n--" + boundary + "--\r\n");
        return out.toByteArray();
    }

    private static byte[] multipart(String boundary, String model, byte[] wav) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(wav.length + 1024);
        String start = "--" + boundary + "\r\n";
        write(out, start);
        write(out, "Content-Disposition: form-data; name=\"model\"\r\n\r\n");
        write(out, model == null ? "" : model);
        write(out, "\r\n");
        write(out, "--" + boundary + "\r\n");
        write(out, "Content-Disposition: form-data; name=\"response_format\"\r\n\r\njson\r\n");
        write(out, "--" + boundary + "\r\n");
        write(out, "Content-Disposition: form-data; name=\"file\"; filename=\"voice.wav\"\r\n");
        write(out, "Content-Type: audio/wav\r\n\r\n");
        out.write(wav);
        write(out, "\r\n--" + boundary + "--\r\n");
        return out.toByteArray();
    }

    private static void write(ByteArrayOutputStream out, String s) throws Exception {
        out.write(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String parseText(String raw) {
        String text = null;
        try {
            JSONObject o = new JSONObject(raw);
            text = o.optString("text", "");
            if (TextUtils.isEmpty(text)) {
                Object r = o.opt("result");
                if (r instanceof JSONArray && ((JSONArray) r).length() > 0) {
                    text = ((JSONArray) r).optString(0, "");
                } else if (r != null) {
                    text = String.valueOf(r);
                }
            }
        } catch (Throwable t) {
            text = raw;
        }
        if (text == null) return "";
        return clean(text);
    }

    public static String clean(String text) {
        if (text == null) return "";
        String s = text;
        s = s.replace("\\n", " ").replace("\\r", " ");
        s = s.replaceAll("<\\|[^|>]*\\|>", " ");
        s = s.replaceAll("\\[[A-Za-z]{2,8}\\]", " ");
        s = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ");
        s = s.replaceAll("^[\"'“”‘’`]+", "").replaceAll("[\"'“”‘’`]+$", "");
        s = s.replaceAll("\\s+", " ").trim();
        if ("null".equalsIgnoreCase(s) || "[BLANK_AUDIO]".equalsIgnoreCase(s)
                || "(silence)".equalsIgnoreCase(s)) return "";
        return s.trim();
    }

    private static String asrError(int code, String raw) {
        String detail = "";
        try {
            JSONObject o = new JSONObject(raw);
            detail = o.optString("message", "");
            if (detail.isEmpty() && o.optJSONObject("error") != null) {
                detail = o.optJSONObject("error").optString("message", "");
            }
        } catch (Throwable ignored) {
        }
        switch (code) {
            case 401:
            case 403:
                return "ASR Key 无效或权限不足";
            case 404:
                return "语音识别接口不存在，请检查设置";
            case 413:
                return "录音太长，请说短一点";
            case 429:
                return "语音识别请求太频繁，请稍后再试";
            case 503:
                return "语音识别服务繁忙，请稍后重试";
            case 504:
                return "语音识别超时，请重试";
            default:
                return detail.isEmpty() ? ("语音识别失败（HTTP " + code + "）") : detail;
        }
    }

    private static class AsrException extends Exception {
        AsrException(String message) {
            super(message);
        }
    }
}
