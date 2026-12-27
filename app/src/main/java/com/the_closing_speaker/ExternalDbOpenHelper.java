package com.the_closing_speaker;

import android.app.ProgressDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Created by jacob on 3/19/16.
 */
public class ExternalDbOpenHelper extends SQLiteOpenHelper {

    //Path to the device folder with databases
    public static String DB_PATH;

    //Database file name
    public static String DB_NAME;
    public SQLiteDatabase database;
    public final Context context;

    public SQLiteDatabase getDb() {
        return database;
    }

    public ExternalDbOpenHelper(Context context) {
        super(context, ExternalDbContract.DB_NAME, null, ExternalDbContract.DB_VERSION);
        this.context = context;
        //Write a full path to the databases of your application
        String packageName = context.getPackageName();
        DB_PATH = context.getDatabasePath(ExternalDbContract.DB_NAME).getParent() + "/";
        DB_NAME = ExternalDbContract.DB_NAME;
        //openDataBase();
    }

    private static final Object COPY_LOCK = new Object();
    private static final String PREFS = "quotes_db";
    private static final String PREF_VERSION = "version";

    // Copies the database from the app's assets the first time, and again when
    // ExternalDbContract.DB_VERSION goes up. Safe to call from several threads.
    public void createDataBase() {
        synchronized (COPY_LOCK) {
            File dbFile = new File(DB_PATH + DB_NAME);
            int copiedVersion = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getInt(PREF_VERSION, 0);
            if (dbFile.exists() && dbFile.length() > 0 && copiedVersion == ExternalDbContract.DB_VERSION) {
                return;
            }
            try {
                copyDataBase();
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putInt(PREF_VERSION, ExternalDbContract.DB_VERSION).apply();
            } catch (IOException e) {
                Log.e(this.getClass().toString(), "Copying error", e);
                throw new Error("Error copying database!");
            }
        }
    }

    //Method for copying the database
    private void copyDataBase() throws IOException {
        File dir = new File(DB_PATH);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Cannot create " + DB_PATH);
        }
        File tmp = new File(DB_PATH + DB_NAME + ".tmp");
        File out = new File(DB_PATH + DB_NAME);
        InputStream externalDbStream = context.getAssets().open(DB_NAME);
        OutputStream localDbStream = new FileOutputStream(tmp);
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = externalDbStream.read(buffer)) > 0) {
            localDbStream.write(buffer, 0, bytesRead);
        }
        localDbStream.flush();
        localDbStream.close();
        externalDbStream.close();
        if (!tmp.renameTo(out)) {
            throw new IOException("Cannot move database into place");
        }
    }

    public SQLiteDatabase openDataBase() throws SQLException {
        String path = DB_PATH + DB_NAME;
        if (database == null) {
            createDataBase();
            database = SQLiteDatabase.openDatabase(path, null,
                    SQLiteDatabase.OPEN_READWRITE);
        }
        return database;
    }

    @Override
    public synchronized void close() {
        if (database != null) {
            database.close();
        }
        super.close();
    }
    @Override
    public void onCreate(SQLiteDatabase db) {
//        createDataBase();
    }
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if(newVersion>oldVersion)
            try {
                String[] mSelectionArgs = {"true"};
                final Cursor mCursor = db.rawQuery("SELECT _id, Favorite FROM quotes WHERE Favorite = ?",
                        mSelectionArgs);

                Log.v("LOG_TAG", String.valueOf(mCursor.getCount()));

                copyDataBase();
                final ContentValues values = new ContentValues();
                values.put(ExternalDbContract.QuoteEntry.FAVORITE, "true");
                try {
                    while (mCursor.moveToNext()) {
                        db.update("quotes", values, "_id=" + mCursor.getInt(0), null);
                    }
                }finally{
                    mCursor.close();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
    }
}