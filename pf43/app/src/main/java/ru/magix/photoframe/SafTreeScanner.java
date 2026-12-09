package ru.magix.photoframe;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

/** API 21+ document-tree traversal, isolated from the Android 4.x code path. */
public final class SafTreeScanner {
    private final Context context;
    private final MainActivity activity;
    private final int scanToken;
    // Защита от циклических/повторяющихся ссылок в нестандартных DocumentsProvider.
    private final Set<String> visitedDocumentIds = new HashSet<String>();
    private final Set<String> emittedPhotoUris = new HashSet<String>();

    public SafTreeScanner(MainActivity activity, int scanToken) {
        this.activity = activity;
        this.scanToken = scanToken;
        this.context = activity.getApplicationContext();
    }

    public boolean scan(Uri tree, List<String> out, int[] dirs, List<String> excluded) {
        if (Build.VERSION.SDK_INT < 21 || tree == null || !activity.isScanCurrent(scanToken)) return false;
        Cursor probe = null;
        try {
            String treeId = DocumentsContract.getTreeDocumentId(tree);
            Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, treeId);
            // Проверяем доступ отдельно: ранее ошибки DocumentsProvider молча
            // превращались в пустой список, из-за чего казалось, что папка пуста.
            probe = context.getContentResolver().query(root,
                    new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID},
                    null, null, null);
            if (probe == null || !probe.moveToFirst()) return false;
            probe.close();
            probe = null;
            if (!activity.isScanCurrent(scanToken)) return false;
            walk(tree, root, out, dirs, 0, excluded, "");
            return activity.isScanCurrent(scanToken);
        } catch (SecurityException denied) {
            return false;
        } catch (Throwable unavailable) {
            return false;
        } finally {
            if (probe != null) try { probe.close(); } catch (Throwable ignored) { }
        }
    }

    private void walk(Uri tree, Uri document, List<String> out, int[] dirs,
                      int depth, List<String> excluded, String relative) {
        if (!activity.isScanCurrent(scanToken) || out.size() >= 5000 || dirs[0] >= 10000 || depth > 32) return;
        Cursor cursor = null;
        try {
            String documentId = DocumentsContract.getDocumentId(document);
            if (documentId == null || !visitedDocumentIds.add(documentId)) return;
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId);
            cursor = context.getContentResolver().query(children,
                    new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                            DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null);
            if (cursor == null) return;
            while (activity.isScanCurrent(scanToken) && cursor.moveToNext()
                    && out.size() < 5000 && dirs[0] < 10000) {
                String id = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (id == null || name == null) continue;
                String rel = relative.length() == 0 ? name : relative + "/" + name;
                if (excludedPath(rel, excluded)) continue;
                Uri child = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    dirs[0]++;
                    walk(tree, child, out, dirs, depth + 1, excluded, rel);
                } else if (isImage(name)) {
                    String photoUri = child.toString();
                    // Некоторые провайдеры возвращают один документ более одного раза.
                    // Не добавляем дубликат в плейлист и галерею.
                    if (emittedPhotoUris.add(photoUri)) out.add(photoUri);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) try { cursor.close(); } catch (Throwable ignored) { }
        }
    }

    private boolean excludedPath(String path, List<String> rules) {
        if (rules == null || rules.isEmpty()) return false;
        String normalized = path.replace('\\', '/').toLowerCase(java.util.Locale.US);
        String[] segments = normalized.split("/");
        for (int i = 0; i < rules.size(); i++) {
            String rule = rules.get(i);
            if (normalized.equals(rule) || normalized.startsWith(rule + "/")) return true;
            for (int j = 0; j < segments.length; j++) if (segments[j].equals(rule)) return true;
        }
        return false;
    }

    private boolean isImage(String name) {
        String n = name.toLowerCase(java.util.Locale.US);
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                || n.endsWith(".gif") || n.endsWith(".bmp") || n.endsWith(".webp");
    }
}
