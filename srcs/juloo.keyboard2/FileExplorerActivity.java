package juloo.keyboard2;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.database.Cursor;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.widget.ScrollView;
import android.view.View;
import android.view.Gravity;
import android.graphics.Typeface;
import android.widget.Toast;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class FileExplorerActivity extends Activity
{
  private static final int REQUEST_FOLDER = 1201;
  private static final int MAX_FILE_SIZE = 2 * 1024 * 1024;
  private static final String PREFS = "file_explorer_settings";
  private static final String TREE_KEY = "file_explorer_tree_uri";

  private Uri treeUri;
  private String rootId;
  private String currentId;
  private String currentName = "Download";

  private final ArrayList<String> folderIds = new ArrayList<>();
  private final ArrayList<String> folderNames = new ArrayList<>();

  private LinearLayout content;
  private TextView pathView;

  private static final Set<String> TEXT_EXTENSIONS = new HashSet<>();
  static {
    String[] extensions = {
      "txt", "py", "sh", "bash", "json", "xml", "md", "csv",
      "yaml", "yml", "html", "htm", "css", "js", "java", "kt",
      "dart", "log", "conf", "properties", "ini", "toml", "sql",
      "c", "h", "cpp", "hpp", "rs", "go", "gradle", "kts",
      "gitignore", "env", "makefile", "php", "rb", "pl", "lua"
    };
    for (String ext : extensions) TEXT_EXTENSIONS.add(ext);
  }

  @Override
  public void onCreate(Bundle state)
  {
    super.onCreate(state);

    buildScreen();

    SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
    String saved = prefs.getString(TREE_KEY, null);

    if (saved == null) {
      chooseFolder();
      return;
    }

    try {
      treeUri = Uri.parse(saved);
      rootId = DocumentsContract.getTreeDocumentId(treeUri);
      currentId = rootId;
      folderIds.clear();
      folderNames.clear();
      folderIds.add(rootId);
      folderNames.add("Folder utama");
      showFiles();
    } catch (Exception e) {
      chooseFolder();
    }
  }

  private int dp(float value)
  {
    return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
  }

  private void buildScreen()
  {
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setPadding(dp(12), dp(8), dp(12), dp(8));

    LinearLayout header = new LinearLayout(this);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);

    TextView title = new TextView(this);
    title.setText("File Explorer");
    title.setTextSize(20);
    title.setTypeface(null, Typeface.BOLD);
    header.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));

    Button change = new Button(this);
    change.setText("Pilih Folder");
    change.setOnClickListener(v -> chooseFolder());
    header.addView(change);

    root.addView(header);

    pathView = new TextView(this);
    pathView.setTextSize(13);
    pathView.setPadding(dp(4), dp(8), dp(4), dp(8));
    root.addView(pathView);

    ScrollView scroll = new ScrollView(this);
    content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(content);

    root.addView(scroll, new LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

    setContentView(root);
  }

  private void chooseFolder()
  {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    intent.addFlags(
      Intent.FLAG_GRANT_READ_URI_PERMISSION |
      Intent.FLAG_GRANT_WRITE_URI_PERMISSION |
      Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
    );
    startActivityForResult(intent, REQUEST_FOLDER);
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data)
  {
    super.onActivityResult(requestCode, resultCode, data);

    if (requestCode != REQUEST_FOLDER) return;

    if (resultCode != RESULT_OK || data == null || data.getData() == null) {
      Toast.makeText(this, "Folder belum dipilih. Tekan Pilih Folder untuk mencoba lagi.",
        Toast.LENGTH_LONG).show();
      return;
    }

    treeUri = data.getData();

    try {
      int flags = data.getFlags() &
        (Intent.FLAG_GRANT_READ_URI_PERMISSION |
         Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

      getContentResolver().takePersistableUriPermission(treeUri, flags);

      getSharedPreferences(PREFS, MODE_PRIVATE)
        .edit().putString(TREE_KEY, treeUri.toString()).apply();

      rootId = DocumentsContract.getTreeDocumentId(treeUri);
      currentId = rootId;
      currentName = "Folder utama";

      folderIds.clear();
      folderNames.clear();
      folderIds.add(rootId);
      folderNames.add(currentName);

      showFiles();
    } catch (Exception e) {
      Toast.makeText(this, "Gagal membuka folder: " + e.getMessage(),
        Toast.LENGTH_LONG).show();
    }
  }

  private Uri documentUri(String documentId)
  {
    return DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
  }

  private void showFiles()
  {
    content.removeAllViews();
    pathView.setText("Lokasi: " + currentName);

    if (!currentId.equals(rootId)) {
      addRow("⬅  Kembali ke folder sebelumnya", true, () -> goUp());
    }

    Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
      treeUri, currentId);

    String[] projection = {
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE,
      DocumentsContract.Document.COLUMN_SIZE
    };

    boolean found = false;

    try (Cursor cursor = getContentResolver().query(
        childrenUri, projection, null, null,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME + " ASC")) {

      if (cursor != null) {
        int idCol = cursor.getColumnIndex(
          DocumentsContract.Document.COLUMN_DOCUMENT_ID);
        int nameCol = cursor.getColumnIndex(
          DocumentsContract.Document.COLUMN_DISPLAY_NAME);
        int mimeCol = cursor.getColumnIndex(
          DocumentsContract.Document.COLUMN_MIME_TYPE);
        int sizeCol = cursor.getColumnIndex(
          DocumentsContract.Document.COLUMN_SIZE);

        while (cursor.moveToNext()) {
          found = true;

          String id = cursor.getString(idCol);
          String name = cursor.getString(nameCol);
          String mime = cursor.getString(mimeCol);
          long size = sizeCol >= 0 && !cursor.isNull(sizeCol)
            ? cursor.getLong(sizeCol) : -1;

          if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
            addRow("📁  " + name, true, () -> openFolder(id, name));
          } else {
            String displaySize = size >= 0
              ? "  (" + formatSize(size) + ")" : "";

            addRow("📄  " + name + displaySize, false,
              () -> copyFile(id, name, mime, size));
          }
        }
      }
    } catch (Exception e) {
      getSharedPreferences(PREFS, MODE_PRIVATE)
        .edit().remove(TREE_KEY).apply();

      content.removeAllViews();
      addRow("Akses folder gagal atau izin sudah dicabut.",
        false, () -> {});
      addRow("Pilih folder kembali", true, () -> chooseFolder());
      return;
    }

    if (!found) {
      addRow("Folder kosong", false, () -> {});
    }
  }

  private String formatSize(long size)
  {
    if (size < 1024) return size + " B";
    if (size < 1024 * 1024) return (size / 1024) + " KB";
    return String.format("%.1f MB", size / (1024.0 * 1024.0));
  }

  private void addRow(String label, boolean folder, Runnable action)
  {
    TextView row = new TextView(this);
    row.setText(label);
    row.setTextSize(15);
    row.setPadding(dp(12), dp(14), dp(12), dp(14));
    row.setBackgroundResource(android.R.drawable.list_selector_background);
    row.setOnClickListener(v -> action.run());

    content.addView(row, new LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

    View divider = new View(this);
    divider.setBackgroundColor(0xFFDDDDDD);
    content.addView(divider, new LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
  }

  private void openFolder(String id, String name)
  {
    currentId = id;
    currentName = name;
    folderIds.add(id);
    folderNames.add(name);
    showFiles();
  }

  private void goUp()
  {
    if (folderIds.size() <= 1) return;

    folderIds.remove(folderIds.size() - 1);
    folderNames.remove(folderNames.size() - 1);

    int last = folderIds.size() - 1;
    currentId = folderIds.get(last);
    currentName = folderNames.get(last);
    showFiles();
  }

  private void copyFile(String id, String name, String mime, long size)
  {
    String lower = name.toLowerCase();
    int dot = lower.lastIndexOf('.');
    String extension = dot >= 0 ? lower.substring(dot + 1) : "";

    boolean textFile = TEXT_EXTENSIONS.contains(extension) ||
      (mime != null && (mime.startsWith("text/") ||
       mime.equals("application/json") ||
       mime.equals("application/xml")));

    if (!textFile) {
      Toast.makeText(this, "Format file belum didukung sebagai teks",
        Toast.LENGTH_SHORT).show();
      return;
    }

    if (size > MAX_FILE_SIZE) {
      Toast.makeText(this, "File terlalu besar (maksimal 2 MB)",
        Toast.LENGTH_LONG).show();
      return;
    }

    try (InputStream input = getContentResolver().openInputStream(documentUri(id));
         ByteArrayOutputStream output = new ByteArrayOutputStream()) {

      if (input == null) throw new Exception("File tidak dapat dibuka");

      byte[] buffer = new byte[8192];
      int count;
      int total = 0;

      while ((count = input.read(buffer)) != -1) {
        total += count;
        if (total > MAX_FILE_SIZE) {
          throw new Exception("File melebihi batas 2 MB");
        }
        output.write(buffer, 0, count);
      }

      String text = new String(output.toByteArray(), "UTF-8");

      ClipboardManager clipboard =
        (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
      clipboard.setPrimaryClip(ClipData.newPlainText(name, text));

      Toast.makeText(this, "Disalin: " + name, Toast.LENGTH_SHORT).show();
      finish();

    } catch (Exception e) {
      Toast.makeText(this, "Gagal menyalin: " + e.getMessage(),
        Toast.LENGTH_LONG).show();
    }
  }

  @Override
  public void onBackPressed()
  {
    if (folderIds.size() > 1) {
      goUp();
    } else {
      super.onBackPressed();
    }
  }
}
