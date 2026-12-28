package com.talkzone.app;

import android.content.res.Configuration;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.*;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // العربية هي اللغة الافتراضية عند أول تشغيل
        if (AppCompatDelegate.getApplicationLocales().isEmpty()) setLanguage("ar");
        setContentView(R.layout.activity_main);
        findViewById(R.id.btnLanguage).setOnClickListener(v -> {
            String current = getResources().getConfiguration().getLocales().get(0).getLanguage();
            setLanguage(current.equals("ar") ? "en" : "ar");
        });
        findViewById(R.id.btnTheme).setOnClickListener(v -> toggleTheme());
        auth = FirebaseAuth.getInstance();
        auth.setLanguageCode(getResources().getConfiguration().getLocales().get(0).getLanguage());
        click(R.id.btnLogin, () -> signIn(false));
        click(R.id.btnRegister, () -> signIn(true));
        click(R.id.btnReset, () -> {
            String email = text(R.id.email);
            if (email.isEmpty()) { toast(R.string.fill_fields); return; }
            auth.sendPasswordResetEmail(email).addOnCompleteListener(t -> {
                if (t.isSuccessful()) toast(R.string.check_email); else error(t.getException());
            });
        });
        click(R.id.btnResend, this::sendVerification);
        click(R.id.btnVerified, () -> {
            FirebaseUser user = auth.getCurrentUser();
            if (user == null) return;
            user.reload().addOnCompleteListener(t -> {
                if (!t.isSuccessful()) { error(t.getException()); return; }
                render();
                if (!user.isEmailVerified()) toast(R.string.not_verified);
            });
        });
        click(R.id.btnLogout, () -> { auth.signOut(); render(); });
        click(R.id.btnChats, () -> startActivity(new android.content.Intent(this, ChatsActivity.class)));
        render();
    }

    private FirebaseAuth auth;

    private void signIn(boolean create) {
        String email = text(R.id.email);
        String password = ((TextView) findViewById(R.id.password)).getText().toString();
        if (email.isEmpty() || password.isEmpty()) { toast(R.string.fill_fields); return; }
        busy(true);
        (create ? auth.createUserWithEmailAndPassword(email, password)
                : auth.signInWithEmailAndPassword(email, password)).addOnCompleteListener(this, t -> {
            busy(false);
            if (!t.isSuccessful()) { error(t.getException()); return; }
            ((TextView) findViewById(R.id.password)).setText("");
            if (create) sendVerification();
            render();
        });
    }

    private void sendVerification() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        user.sendEmailVerification().addOnCompleteListener(t -> {
            if (t.isSuccessful()) toast(R.string.check_email); else error(t.getException());
        });
    }

    private void render() {
        FirebaseUser user = auth.getCurrentUser();
        boolean verified = user != null && user.isEmailVerified();
        show(R.id.authBox, user == null);
        show(R.id.verifyBox, user != null && !verified);
        show(R.id.homeBox, verified);
        show(R.id.btnLogout, user != null);
        if (user != null) {
            ((TextView) findViewById(R.id.verifyText)).setText(getString(R.string.verify_msg, user.getEmail()));
            ((TextView) findViewById(R.id.homeText)).setText(getString(R.string.signed_in, user.getEmail()));
        }
    }

    private void error(Exception e) {
        if (e instanceof FirebaseAuthWeakPasswordException) toast(R.string.weak);
        else if (e instanceof FirebaseAuthUserCollisionException) toast(R.string.exists);
        else if (e instanceof FirebaseAuthInvalidCredentialsException
                || e instanceof FirebaseAuthInvalidUserException) toast(R.string.wrong);
        else if (e instanceof FirebaseNetworkException) toast(R.string.network);
        else Toast.makeText(this, e == null ? "Error" : e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
    }

    private void busy(boolean b) {
        findViewById(R.id.btnLogin).setEnabled(!b);
        findViewById(R.id.btnRegister).setEnabled(!b);
    }

    private void click(int id, Runnable action) { findViewById(id).setOnClickListener(v -> action.run()); }
    private void show(int id, boolean visible) { findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE); }
    private String text(int id) { return ((TextView) findViewById(id)).getText().toString().trim(); }
    private void toast(int id) { Toast.makeText(this, id, Toast.LENGTH_LONG).show(); }

    private void setLanguage(String tag) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag));
    }

    private void toggleTheme() {
        boolean dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int mode = dark ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES;
        getSharedPreferences("settings", MODE_PRIVATE).edit().putInt("night", mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }
}
