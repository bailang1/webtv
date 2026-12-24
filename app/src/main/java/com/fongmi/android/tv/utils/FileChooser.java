package com.fongmi.android.tv.utils;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.MediaStore;

import androidx.activity.result.ActivityResultLauncher;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.ui.activity.FileActivity;
import com.github.catvod.utils.Path;

import java.io.File;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class FileChooser {

    private final ActivityResultLauncher<Intent> launcher;

    public static FileChooser from(ActivityResultLauncher<Intent> launcher) {
        return new FileChooser(launcher);
    }

    public FileChooser(ActivityResultLauncher<Intent> launcher) {
        this.launcher = launcher;
    }

    public void show() {
        show("*/*");
    }

    public void show(String mimeType) {
        show(mimeType, new String[]{"*/*"});
    }

    public void show(String[] mimeTypes) {
        show("*/*", mimeTypes);
    }

    public void show(String mimeType, String[] mimeTypes) {
        show(mimeType, mimeTypes, false);
    }

    public void show(String mimeType, String[] mimeTypes, boolean allowMultiple) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType(mimeType);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple);
        intent.putExtra("android.content.extra.SHOW_ADVANCED", true);
        List<ResolveInfo> resolveInfos = App.get().getPackageManager().queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY);
        if (resolveInfos.isEmpty() || resolveInfos.get(0).activityInfo.packageName.contains("frameworkpackagestubs")) {
            launcher.launch(new Intent(App.get(), FileActivity.class));
        } else {
            launcher.launch(Intent.createChooser(intent, ""));
        }
    }

    public static boolean isValid(Context context, Uri uri) {
        try {
            return DocumentsContract.isDocumentUri(context, uri) || ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) || ContentResolver.SCHEME_FILE.equalsIgnoreCase(uri.getScheme());
        } catch (Exception e) {
            return false;
        }
    }

    public static String getPathFromUri(Uri uri) {
        return getPathFromUri(App.get(), uri);
    }

    public static List<String> getPathsFromIntent(Intent intent) {
        List<String> paths = new ArrayList<>();
        if (intent == null) return paths;
        ClipData clipData = intent.getClipData();
        if (clipData != null) {
            for (int i = 0; i < clipData.getItemCount(); i++) addPath(paths, clipData.getItemAt(i).getUri());
        }
        addPath(paths, intent.getData());
        return paths;
    }

    private static void addPath(List<String> paths, Uri uri) {
        String path = getPathFromUri(uri);
        if (path != null && !path.isEmpty() && !paths.contains(path)) paths.add(path);
    }

    private static String getPathFromUri(Context context, Uri uri) {
        String path = resolveRealPath(context, uri);
        return path != null ? URLDecoder.decode(path, StandardCharsets.UTF_8) : createFileFromUri(context, uri);
    }

    private static String resolveRealPath(Context context, Uri uri) {
        if (uri == null) return null;
        if (DocumentsContract.isDocumentUri(context, uri)) return getPathFromDocumentUri(context, uri);
        if (ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) return getDataColumn(context, uri);
        if (ContentResolver.SCHEME_FILE.equalsIgnoreCase(uri.getScheme())) return uri.getPath();
        return null;
    }

    /**
     * 对齐 CatTV：能直读真实文件就用真实路径（本地包更新即刷新）；读不了才用 ContentResolver 读字节，
     * 写进 app 私有 config 目录，并复制 "./" 引用的 jar/js/py。
     */
    public static String resolveConfigPath(Context context, Uri uri) {
        String path = resolveRealPath(context, uri);
        if (path != null && !path.isEmpty()) {
            File f = new File(URLDecoder.decode(path, StandardCharsets.UTF_8));
            if (f.isFile() && f.canRead()) return f.getAbsolutePath();
        }
        String copied = copyConfigWithRefs(context, uri, path);
        return copied != null ? copied : getPathFromUri(context, uri);
    }


    private static String getPathFromDocumentUri(Context context, Uri uri) {
        String docId = DocumentsContract.getDocumentId(uri);
        String[] split = docId.split(":", 2);
        if (isExternalStorageDocument(uri)) return getPath(docId, split);
        else if (isDownloadsDocument(uri)) return getPath(context, uri, docId);
        else if (isMediaDocument(uri)) return getPath(context, split);
        else return unknownDocIdPath(context, uri, docId);
    }

    private static String unknownDocIdPath(Context context, Uri uri, String docId) {
        if (docId.startsWith("raw:")) return docId.substring(4);
        if (docId.startsWith("msf:")) return getPath(context, uri, docId);
        if (docId.toLowerCase(Locale.ROOT).startsWith("primary:")) return getPath(docId, docId.split(":", 2));
        if (docId.startsWith("document:") || docId.startsWith("image:") || docId.startsWith("video:") || docId.startsWith("audio:")) return getPath(context, docId.split(":", 2));
        return null;
    }

    private static String getPath(String docId, String[] split) {
        if (split.length < 2 || split[1].isEmpty()) return null;
        if (split[1].startsWith("/")) return split[1];
        if ("primary".equalsIgnoreCase(split[0])) return Environment.getExternalStorageDirectory() + "/" + split[1];
        return "/storage/" + docId.replace(':', '/');
    }

    private static String getPath(Context context, Uri uri, String docId) {
        String fileName = getNameColumn(context, uri);
        if (docId.startsWith("raw:")) {
            return docId.replaceFirst("raw:", "");
        } else if (fileName != null) {
            return Environment.getExternalStorageDirectory() + "/Download/" + fileName;
        } else {
            return getDataColumn(context, ContentUris.withAppendedId(Uri.parse("content://downloads/public_downloads"), Long.parseLong(docId)));
        }
    }

    private static String getPath(Context context, String[] split) {
        return switch (split[0]) {
            case "image" -> getDataColumn(context, ContentUris.withAppendedId(getImageUri(), Long.parseLong(split[1])));
            case "video" -> getDataColumn(context, ContentUris.withAppendedId(getVideoUri(), Long.parseLong(split[1])));
            case "audio" -> getDataColumn(context, ContentUris.withAppendedId(getAudioUri(), Long.parseLong(split[1])));
            default -> getDataColumn(context, ContentUris.withAppendedId(getFilesUri(), Long.parseLong(split[1])));
        };
    }

    public static String createFileFromUri(Context context, Uri uri) {
        String[] projection = {MediaStore.MediaColumns.DISPLAY_NAME};
        try (Cursor cursor = context.getContentResolver().query(uri, projection, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) return null;
            InputStream is = context.getContentResolver().openInputStream(uri);
            if (is == null) return null;
            int column = cursor.getColumnIndexOrThrow(projection[0]);
            File file = cacheFile(cursor.getString(column));
            if (file == null) return null;
            Path.copy(is, file);
            return file.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Resolves a provider-supplied display name to a file directly inside the cache dir.
     *
     * <p>The name comes from a ContentProvider that the caller may control entirely, so it is
     * never treated as a path: only the last component survives, and the canonical result must
     * still sit under the cache root. Without this a name like {@code ../shared_prefs/x.xml}
     * escapes into the app's private directories.</p>
     */
    private static File cacheFile(String displayName) {
        if (displayName == null) return null;
        String name = new File(displayName.trim()).getName();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) return null;
        StringBuilder clean = new StringBuilder(name.length());
        for (int i = 0; i < name.length() && clean.length() < 128; i++) {
            char c = name.charAt(i);
            if (!Character.isISOControl(c)) clean.append(c);
        }
        if (clean.length() == 0) return null;
        File dir = Path.cache();
        File file = new File(dir, clean.toString());
        try {
            String root = dir.getCanonicalPath();
            String path = file.getCanonicalPath();
            if (!path.startsWith(root + File.separator)) return null;
            return path.equals(root) ? null : file;
        } catch (Exception e) {
            return null;
        }
    }

    private static String getDataColumn(Context context, Uri uri) {
        String[] projection = {MediaStore.MediaColumns.DATA};
        try (Cursor cursor = context.getContentResolver().query(uri, projection, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) return null;
            return cursor.getString(cursor.getColumnIndexOrThrow(projection[0]));
        } catch (Exception e) {
            return null;
        }
    }

    private static String getNameColumn(Context context, Uri uri) {
        String[] projection = {MediaStore.MediaColumns.DISPLAY_NAME};
        try (Cursor cursor = context.getContentResolver().query(uri, projection, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) return null;
            return cursor.getString(cursor.getColumnIndexOrThrow(projection[0]));
        } catch (Exception e) {
            return null;
        }
    }

    private static Uri getImageUri() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL);
        } else {
            return MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        }
    }

    private static Uri getVideoUri() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL);
        } else {
            return MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        }
    }

    private static Uri getAudioUri() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL);
        } else {
            return MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        }
    }

    public static Uri getFilesUri() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL);
        } else {
            return MediaStore.Files.getContentUri("external");
        }
    }

    private static boolean isExternalStorageDocument(Uri uri) {
        return "com.android.externalstorage.documents".equals(uri.getAuthority());
    }

    private static boolean isDownloadsDocument(Uri uri) {
        return "com.android.providers.downloads.documents".equals(uri.getAuthority());
    }

    private static boolean isMediaDocument(Uri uri) {
        return "com.android.providers.media.documents".equals(uri.getAuthority());
    }

    private static final long MAX_CONFIG_SIZE = 32L * 1024 * 1024;
    private static final long MAX_REF_FILE_SIZE = 32L * 1024 * 1024;
    private static final long MAX_REF_TOTAL_SIZE = 64L * 1024 * 1024;
    private static final Pattern RELATIVE_REF = Pattern.compile("\"\\./([^\"\\\\]*)");

    private static String copyConfigWithRefs(Context context, Uri uri, String resolvedPath) {
        try {
            byte[] data = readBytes(context, uri, MAX_CONFIG_SIZE);
            if (data == null) return null;
            String text = new String(data, StandardCharsets.UTF_8);
            List<String> refs = relativeRefs(text);
            File base = new File(context.getExternalFilesDir(null), "config");
            File dir = refs.isEmpty() ? base : new File(base, md5(uri.toString()));
            String name = getDisplayName(context, uri);
            if (name == null || name.isEmpty()) return null;
            File file = new File(dir, name);
            if (!writeBytes(file, data)) return null;
            File sourceDir = resolvedPath != null ? new File(resolvedPath).getParentFile() : null;
            if (sourceDir != null && !refs.isEmpty()) copyRefs(sourceDir, dir, refs);
            return file.getAbsolutePath();
        } catch (Throwable e) {
            return null;
        }
    }

    private static List<String> relativeRefs(String text) {
        LinkedHashSet<String> refs = new LinkedHashSet<>();
        Matcher matcher = RELATIVE_REF.matcher(text);
        while (matcher.find()) {
            String raw = matcher.group(1);
            int cut = raw.length();
            for (char c : new char[]{';', '?', '#'}) { int i = raw.indexOf(c); if (i >= 0) cut = Math.min(cut, i); }
            raw = raw.substring(0, cut);
            if (raw.isEmpty() || raw.endsWith("/") || raw.contains("..")) continue;
            refs.add(raw);
        }
        return new ArrayList<>(refs);
    }

    private static void copyRefs(File sourceDir, File destDir, List<String> refs) {
        long total = 0;
        for (String ref : refs) {
            File source = new File(sourceDir, ref);
            if (!source.isFile() || !source.canRead()) continue;
            long size = source.length();
            if (size > MAX_REF_FILE_SIZE || total + size > MAX_REF_TOTAL_SIZE) continue;
            File target = new File(destDir, ref);
            try {
                copyFile(source, target);
                total += size;
            } catch (Throwable ignored) { }
        }
    }

    private static void copyFile(File source, File target) throws Exception {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (InputStream input = new FileInputStream(source); OutputStream output = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int length;
            while ((length = input.read(buffer)) != -1) output.write(buffer, 0, length);
        }
    }

    private static byte[] readBytes(Context context, Uri uri, long limit) {
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) return null;
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            long total = 0;
            int length;
            while ((length = input.read(buffer)) != -1) {
                total += length;
                if (total > limit) return null;
                output.write(buffer, 0, length);
            }
            return output.toByteArray();
        } catch (Throwable e) {
            return null;
        }
    }

    private static boolean writeBytes(File file, byte[] data) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (OutputStream output = new FileOutputStream(file)) { output.write(data); }
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static String getDisplayName(Context context, Uri uri) {
        String name = getNameColumn(context, uri);
        if (name == null) name = uri.getLastPathSegment();
        if (name == null) return null;
        name = new File(name).getName();
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < name.length() && clean.length() < 128; i++) {
            char c = name.charAt(i);
            if (!Character.isISOControl(c)) clean.append(c);
        }
        return clean.length() == 0 ? null : clean.toString();
    }

    private static String md5(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable e) {
            return null;
        }
    }
}