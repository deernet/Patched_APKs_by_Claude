package android.view;
public final class MotionEvent { public static final int ACTION_DOWN = 0; public static final int ACTION_UP = 1;
  public static final int ACTION_MOVE = 2; public static final int ACTION_CANCEL = 3; public static final int ACTION_SCROLL = 8;
  public static final int AXIS_VSCROLL = 9; public static final int AXIS_HSCROLL = 10;
  public static final int TOOL_TYPE_FINGER = 1; public static final int TOOL_TYPE_MOUSE = 3;
  public static final class PointerProperties { public int id; public int toolType; public PointerProperties(){throw new RuntimeException();} }
  public static final class PointerCoords { public float x; public float y; public float pressure; public float size;
    public PointerCoords(){throw new RuntimeException();} public void setAxisValue(int axis, float value){throw new RuntimeException();} }
  public static MotionEvent obtain(long downTime, long eventTime, int action, float x, float y, int metaState){throw new RuntimeException();}
  public static MotionEvent obtain(long downTime, long eventTime, int action, int pointerCount, PointerProperties[] pointerProperties,
      PointerCoords[] pointerCoords, int metaState, int buttonState, float xPrecision, float yPrecision, int deviceId,
      int edgeFlags, int source, int flags){throw new RuntimeException();}
  public final void setSource(int source){throw new RuntimeException();}
  public final void recycle(){throw new RuntimeException();} }
