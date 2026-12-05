package android.view;
public interface WindowManager {
  void addView(View view, ViewGroup.LayoutParams params);
  void removeView(View view);
  class LayoutParams extends ViewGroup.LayoutParams {
    public static final int TYPE_APPLICATION_SUB_PANEL = 1002;
    public static final int FLAG_NOT_FOCUSABLE = 0x00000008; public static final int FLAG_NOT_TOUCHABLE = 0x00000010;
    public LayoutParams(int w, int h, int type, int flags, int format){super(w, h);}
  }
}
