package android.view;
public abstract class ViewGroup extends View implements ViewParent {
  public static final int FOCUS_BEFORE_DESCENDANTS = 0x20000;
  public static final int FOCUS_AFTER_DESCENDANTS = 0x40000;
  public static final int FOCUS_BLOCK_DESCENDANTS = 0x60000;
  public interface OnHierarchyChangeListener { void onChildViewAdded(View p, View c); void onChildViewRemoved(View p, View c); }
  public static class LayoutParams { public static final int MATCH_PARENT = -1; public LayoutParams(int w, int h){throw new RuntimeException();} }
  public int getChildCount(){throw new RuntimeException();} public View getChildAt(int i){throw new RuntimeException();}
  public void setOnHierarchyChangeListener(OnHierarchyChangeListener l){throw new RuntimeException();}
  public int getDescendantFocusability(){throw new RuntimeException();} public void setDescendantFocusability(int f){throw new RuntimeException();}
}
