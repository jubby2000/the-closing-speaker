package com.the_closing_speaker;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.support.annotation.MainThread;
import android.support.annotation.NonNull;
import android.support.annotation.StringRes;
import android.support.design.widget.Snackbar;
import android.support.v7.app.AlertDialog;
import android.support.v7.app.AppCompatActivity;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.View;

import com.firebase.ui.auth.AuthUI;
import com.firebase.ui.auth.ErrorCodes;
import com.firebase.ui.auth.IdpResponse;
import com.firebase.ui.auth.ResultCodes;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

public class FirebaseLoginActivity extends AppCompatActivity {

    private static final int RC_SIGN_IN = 123;

    View mRootView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_firebase_login);
        mRootView = findViewById(R.id.login_root);

        final FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            openMain();
        } else {
            // Start with an anonymous account so likes work at once. The user can link a
            // Google account later (menu in MainActivity) to keep likes on a new phone.
            auth.signInAnonymously().addOnCompleteListener(this, new OnCompleteListener<AuthResult>() {
                @Override
                public void onComplete(@NonNull Task<AuthResult> task) {
                    if (task.isSuccessful()) {
                        openMain();
                    } else {
                        showSnackbar(R.string.no_internet_connection);
                    }
                }
            });
        }
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    //TODO move these to an activity that is already signed in - ie mainactivity
//    public void deleteAccountClicked() {
//
//        AlertDialog dialog = new AlertDialog.Builder(this)
//                .setMessage("Are you sure you want to delete this account?")
//                .setPositiveButton("Yes, nuke it!", new DialogInterface.OnClickListener() {
//                    @Override
//                    public void onClick(DialogInterface dialogInterface, int i) {
//                        deleteAccount();
//                    }
//                })
//                .setNegativeButton("No", null)
//                .create();
//
//        dialog.show();
//    }
//
//    private void deleteAccount() {
//        AuthUI.getInstance()
//                .delete(this)
//                .addOnCompleteListener(new OnCompleteListener<Void>() {
//                    @Override
//                    public void onComplete(@NonNull Task<Void> task) {
//                        if (task.isSuccessful()) {
//                            startActivity(FirebaseLoginActivity.createIntent(SignedInActivity.this));
//                            finish();
//                        } else {
//                            showSnackbar(R.string.delete_account_failed);
//                        }
//                    }
//                });
//    }
//
//    @OnClick(R.id.sign_out)
//    public void signOut() {
//        AuthUI.getInstance()
//                .signOut(this)
//                .addOnCompleteListener(new OnCompleteListener<Void>() {
//                    @Override
//                    public void onComplete(@NonNull Task<Void> task) {
//                        if (task.isSuccessful()) {
//                            startActivity(FirebaseLoginActivity.createIntent(SignedInActivity.this));
//                            finish();
//                        } else {
//                            showSnackbar(R.string.sign_out_failed);
//                        }
//                    }
//                });
//    }
//
//    public void onClick(View v) {
//        if (v.getId() == R.id.sign_out) {
//            AuthUI.getInstance()
//                    .signOut(this)
//                    .addOnCompleteListener(new OnCompleteListener<Void>() {
//                        public void onComplete(@NonNull Task<Void> task) {
//                            // user is now signed out
//                            startActivity(new Intent(MyActivity.this, FirebaseLoginActivity.class));
//                            finish();
//                        }
//                    });
//        }
//        if(v.getId() == R.id.delete) {
//            AuthUI.getInstance()
//                    .delete(this)
//                    .addOnCompleteListener(new OnCompleteListener<Void>() {
//                        @Override
//                        public void onComplete(@NonNull Task<Void> task) {
//                            if (task.isSuccessful()) {
//                                // Deletion succeeded
//                                startActivity(new Intent(MyActivity.this, FirebaseLoginActivity.class));
//                                finish();
//                            } else {
//                                // Deletion failed
//                            }
//                        }
//                    });
//        }
//    }
//
//    public static Intent createIntent(Context context, IdpResponse idpResponse) {
//        Intent in = IdpResponse.getIntent(idpResponse);
//        in.setClass(context, SignedInActivity.class);
//        return in;
//    }

    @MainThread
    private void showSnackbar(@StringRes int errorMessageRes) {
        Snackbar.make(mRootView, errorMessageRes, Snackbar.LENGTH_LONG)
                .show();
    }


}
