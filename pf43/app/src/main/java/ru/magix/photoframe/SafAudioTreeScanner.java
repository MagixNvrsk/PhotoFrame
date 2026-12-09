package ru.magix.photoframe;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** API 21+ SAF traversal for local audio; isolated from Android 4.x code paths. */
public final class SafAudioTreeScanner {
    private SafAudioTreeScanner() { }

    public static List<String[]> scan(Context context, Uri tree) {
        List<String[]> out = new ArrayList<String[]>();
        if (Build.VERSION.SDK_INT < 21 || tree == null) return out;
        Set<String> visited = new HashSet<String>();
        try {
            String id = DocumentsContract.getTreeDocumentId(tree);
            Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, id);
            walk(context, tree, root, out, visited, 0);
        } catch (Throwable ignored) { }
        return out;
    }

    private static void walk(Context context, Uri tree, Uri document,
                             List<String[]> out, Set<String> visited, int depth) {
        if (depth > 32 || out.size() >= 2000) return;
        Cursor cursor = null;
        try {
            String id = DocumentsContract.getDocumentId(document);
            if (id == null || !visited.add(id)) return;
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id);
            cursor = context.getContentResolver().query(children,
                    new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                            DocumentsContract.Document.COLUMN_MIME_TYPE},
                    null, null, null);
            if (cursor == null) return;
            while (cursor.moveToNext() && out.size() < 2000) {
                String childId = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (childId == null || name == null) continue;
                Uri child = DocumentsContract.buildDocumentUriUsingTree(tree, childId);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    walk(context, tree, child, out, visited, depth + 1);
                } else if (isAudio(name)) {
                    out.add(new String[]{child.toString(), name});
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) try { cursor.close(); } catch (Throwable ignored) { }
        }
    }

    private static boolean isAudio(String name) {
        String n = name.toLowerCase(java.util.Locale.US);
        return n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".aac")
                || n.endsWith(".ogg") || n.endsWith(".wav") || n.endsWith(".flac")
                || n.endsWith(".3gp") || n.endsWith(".mid");
    }
}
