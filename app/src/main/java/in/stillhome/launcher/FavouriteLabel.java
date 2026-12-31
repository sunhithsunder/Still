package in.stillhome.launcher;

import android.content.Context;
import android.text.Layout;
import android.view.MotionEvent;
import android.widget.TextView;

/** Only the name starts a favourite gesture. Leave surrounding space to Home. */
final class FavouriteLabel extends TextView {
    FavouriteLabel(Context context) {
        super(context);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            Layout layout = getLayout();
            if (layout == null) return false;
            // Wrapped names can have short lines even in a wrap-content view.
            // Android's layout includes shaping, letter spacing and text direction.
            int y = (int) event.getY() - getTotalPaddingTop() + getScrollY();
            int line = layout.getLineForVertical(y);
            float x = event.getX() - getTotalPaddingLeft() + getScrollX();
            if (x < layout.getLineLeft(line) || x >= layout.getLineRight(line)) {
                return false;
            }
        }
        return super.dispatchTouchEvent(event);
    }
}
