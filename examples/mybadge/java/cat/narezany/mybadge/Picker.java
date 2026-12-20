package cat.narezany.mybadge;

import android.app.Activity;
import android.app.Fragment;
import android.content.Intent;
import android.os.Bundle;

/** A screenless fragment: the only way a plugin can get an activity result back. */
public final class Picker extends Fragment {
    private static final String TAG = "kitsunet.mybadge.picker";
    private MyBadge owner;

    static void open(Activity activity, MyBadge owner) {
        Picker picker = new Picker();
        picker.owner = owner;
        picker.setRetainInstance(true);
        activity.getFragmentManager().beginTransaction().add(picker, TAG).commit();
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        if (owner == null) return;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(intent, 1);
        } catch (Throwable error) {
            owner.failed(error);
            leave();
        }
    }

    @Override
    public void onActivityResult(int request, int result, Intent data) {
        if (owner != null && result == Activity.RESULT_OK && data != null && data.getData() != null) {
            owner.take(data.getData());
        }
        leave();
    }

    private void leave() {
        if (getFragmentManager() != null) {
            getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();
        }
    }
}
