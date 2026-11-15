package io.github.belmantegu.usfivpc;

import android.hardware.input.InputManager;
import android.os.Bundle;
import android.view.InputDevice;
import android.view.ViewGroup;

import org.libsdl.app.SDLActivity;

/**
 * The game: SDL3 runs libmain.so (the recompiled game + the runtime) with the game folder and the data folder as
 * arguments. A touch pad in the game's colours sits over the picture and hides while a game controller is connected.
 */
public class GameActivity extends SDLActivity implements InputManager.InputDeviceListener {
    private TouchPad pad;

    @Override
    protected String[] getLibraries() { return new String[] {"SDL3", "main"}; }

    @Override
    protected String[] getArguments() {
        String game = getIntent().getStringExtra("game"), data = getIntent().getStringExtra("data");
        return new String[] {game != null ? game : "", data != null ? data : getFilesDir().getPath()};
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (mLayout != null) {
            pad = new TouchPad(this);
            mLayout.addView(pad, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            InputManager im = (InputManager) getSystemService(INPUT_SERVICE);
            im.registerInputDeviceListener(this, null);
            updatePad();
        }
    }

    private void updatePad() {
        boolean controller = false;
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice d = InputDevice.getDevice(id);
            if (d != null && !d.isVirtual() && (d.getSources() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) controller = true;
        }
        if (pad != null) pad.setVisibility(controller ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    @Override public void onInputDeviceAdded(int id) { updatePad(); }
    @Override public void onInputDeviceRemoved(int id) { updatePad(); }
    @Override public void onInputDeviceChanged(int id) { updatePad(); }
}
