package juloo.keyboard2;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.View.MeasureSpec;
import android.widget.GridView;

public class NonScrollGridView extends GridView
{
  public NonScrollGridView(Context context, AttributeSet attrs)
  {
    super(context, attrs);
  }

  @Override
  public void onMeasure(int widthMeasureSpec, int heightMeasureSpec)
  {
    int heightSpec = MeasureSpec.makeMeasureSpec(
        Integer.MAX_VALUE >> 2, MeasureSpec.AT_MOST);
    super.onMeasure(widthMeasureSpec, heightSpec);

    ViewGroup.LayoutParams params = getLayoutParams();
    if (params != null)
      params.height = getMeasuredHeight();
  }
}
