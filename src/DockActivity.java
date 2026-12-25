package dev.plasticbuild.label;

import android.app.Activity;
import android.os.Bundle;

/** Apply the same palette to every entry point, including Android's print settings. */
public abstract class DockActivity extends Activity {
    public Appearance appearance;
    protected boolean dialogWindow() { return false; }

    @Override protected void onCreate(Bundle saved) {
        appearance = new Appearance(this);
        appearance.selectTheme(this, dialogWindow());
        super.onCreate(saved);
        appearance.applyWindow(this, dialogWindow());
    }

    @Override protected void onResume() {
        super.onResume();
        // A different screen may have changed the preference while this one was stopped.
        if (!appearance.matches(this) && !isFinishing()
                && getFragmentManager().findFragmentByTag("pb40.direct") == null) recreate();
    }
}
