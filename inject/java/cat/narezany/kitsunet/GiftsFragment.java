package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

public final class GiftsFragment extends com.ss.android.ugc.aweme.profile.ui.ProfileListFragment {
    String uid;

    private PresentsTab.Page shown;

    public GiftsFragment() {
    }

    @Override
    public void hs() {
    }

    @Override
    public boolean isEmpty() {
        return false;
    }

    @Override
    public void pZ(boolean z) {
    }

    public void gk(boolean z) {
    }

    public boolean LJLJLLL() {
        return false;
    }

    public View LJJJJLI() {
        return shown == null ? null : shown.scroller;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle saved) {
        Context context = container != null ? container.getContext() : inflater.getContext();
        Activity activity = null;
        for (Context c = context; c != null; c = c instanceof ContextWrapper ? ((ContextWrapper) c).getBaseContext() : null) {
            if (c instanceof Activity) {
                activity = (Activity) c;
                break;
            }
            if (!(c instanceof ContextWrapper)) break;
        }
        if (activity == null) activity = Watch.here();
        String who = uid != null ? uid : Account.id();
        View anchor = container != null ? container : new View(context);
        PresentsTab.Page page = new PresentsTab.Page(activity, who, anchor);
        page.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        page.setTag(2131402922, this);
        shown = page;
        return page;
    }
}
