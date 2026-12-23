package studio.prismcut;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import android.view.*;
import android.graphics.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w1280dp-h800dp-land-mdpi")
public class SmokeTest {
 static int gestures;
 static void exercise(View v){
  if(v instanceof Wheel||v instanceof Curves||v instanceof android.widget.SeekBar){
    View root=v.getRootView();
    for(int act:new int[]{0,2,2,1,0,2,3}){
      MotionEvent m=MotionEvent.obtain(100,120+act,act,v.getWidth()*(.4f+act*.19f),v.getHeight()*.7f,0);
      v.dispatchTouchEvent(m);m.recycle();
    }
    Assert.assertSame("Control detached while handling a gesture",root,v.getRootView());gestures++;
  }else if(v instanceof ViewGroup){
   ViewGroup group=(ViewGroup)v;
   for(int i=0;i<group.getChildCount();i++)exercise(group.getChildAt(i));
  }
 }
 @Test public void grade(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.refresh();e.gotoPage(1);
  for(int j=0;j<4;j++){
   e.palette=j;e.inspector(true);e.root.measure(View.MeasureSpec.makeMeasureSpec(1280,1073741824),View.MeasureSpec.makeMeasureSpec(800,1073741824));e.root.layout(0,0,1280,800);
   e.root.draw(new Canvas(Bitmap.createBitmap(1280,800,Bitmap.Config.ARGB_8888)));
   gestures=0;exercise(e.dock);exercise(e.side);Assert.assertTrue(gestures>0);
   e.p.current().grade[0]=10;e.commitSlider();e.p.current().addNode();e.applyEdit();
  }
  for(int k:new int[]{0,2,3,4,5,6})e.gotoPage(k);
 }
}
