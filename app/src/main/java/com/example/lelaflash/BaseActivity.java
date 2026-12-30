package com.example.lelaflash;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/** Shows the light / dark icon at the top right of the screen and shared permission helpers. */
public class BaseActivity extends AppCompatActivity {

    /** A screen can return false to hide the icon (e.g. in the middle of a quiz). */
    protected boolean showThemeToggle() {
        return true;
    }

    protected boolean hasMicPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    protected void requestMicPermission(ActivityResultLauncher<String> launcher, int messageRes) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.mic_rationale_title)
                .setMessage(messageRes)
                .setPositiveButton(R.string.allow, (d, w) -> launcher.launch(Manifest.permission.RECORD_AUDIO))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    protected void onMicPermissionDenied() {
        if (!ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.mic_rationale_title)
                    .setMessage(R.string.mic_denied_settings)
                    .setPositiveButton(R.string.open_settings, (d, w) -> {
                        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null));
                        startActivity(i);
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        } else {
            Toast.makeText(this, R.string.mic_denied, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (showThemeToggle()) getMenuInflater().inflate(R.menu.menu_theme, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem item = menu.findItem(R.id.action_theme);
        if (item != null) {
            boolean dark = ThemeHelper.isDark(this);
            item.setIcon(dark ? R.drawable.ic_light_mode : R.drawable.ic_dark_mode);
            item.setTitle(dark ? R.string.theme_to_light : R.string.theme_to_dark);
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_theme) {
            ThemeHelper.toggle(this);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
