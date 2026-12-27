package com.the_closing_speaker;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

/**
 * Turns the anonymous account into a Google account so likes survive a new phone.
 * If that Google account was already used elsewhere, signs in to it instead.
 */
public final class AccountLink {

    public static final int REQUEST_CODE = 9001;

    private AccountLink() {}

    public static boolean isAnonymous() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null || user.isAnonymous();
    }

    public static void start(Activity activity) {
        GoogleSignInOptions options = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(activity.getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        activity.startActivityForResult(GoogleSignIn.getClient(activity, options).getSignInIntent(), REQUEST_CODE);
    }

    /** Call from onActivityResult. Runs onDone on the main thread when the account is ready. */
    public static void handleResult(final Activity activity, Intent data, final Runnable onDone) {
        final GoogleSignInAccount account;
        try {
            account = GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException.class);
        } catch (ApiException e) {
            Toast.makeText(activity, R.string.sign_in_failed, Toast.LENGTH_LONG).show();
            return;
        }
        final AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
        final FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();

        OnCompleteListener<AuthResult> done = new OnCompleteListener<AuthResult>() {
            @Override
            public void onComplete(Task<AuthResult> task) {
                if (task.isSuccessful()) {
                    onDone.run();
                } else {
                    Toast.makeText(activity, R.string.sign_in_failed, Toast.LENGTH_LONG).show();
                }
            }
        };

        if (user != null && user.isAnonymous()) {
            user.linkWithCredential(credential).addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                @Override
                public void onComplete(Task<AuthResult> task) {
                    if (task.isSuccessful()) {
                        onDone.run();
                    } else {
                        // This Google account already has likes from another device. Use it.
                        auth.signInWithCredential(credential).addOnCompleteListener(activity,
                                new OnCompleteListener<AuthResult>() {
                                    @Override
                                    public void onComplete(Task<AuthResult> signIn) {
                                        if (signIn.isSuccessful()) {
                                            onDone.run();
                                        } else {
                                            Toast.makeText(activity, R.string.sign_in_failed,
                                                    Toast.LENGTH_LONG).show();
                                        }
                                    }
                                });
                    }
                }
            });
        } else {
            auth.signInWithCredential(credential).addOnCompleteListener(activity, done);
        }
    }
}
