package android.view;
public final class ViewTreeObserver {
  public interface OnGlobalLayoutListener { void onGlobalLayout(); }
  public interface OnGlobalFocusChangeListener { void onGlobalFocusChanged(View o, View n); }
  public interface OnPreDrawListener { boolean onPreDraw(); }
  public void addOnGlobalLayoutListener(OnGlobalLayoutListener l){throw new RuntimeException();}
  public void addOnGlobalFocusChangeListener(OnGlobalFocusChangeListener l){throw new RuntimeException();}
  public void addOnPreDrawListener(OnPreDrawListener l){throw new RuntimeException();}
}
