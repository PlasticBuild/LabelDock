package dev.plasticbuild.label;

import static org.junit.Assert.*;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import com.plasticbuild.pb40print.Home;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAlertDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,qualifiers="w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AppearanceTest {
    private Context app;

    @Before public void prepare(){
        app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("updates",0).edit().putLong("checked",System.currentTimeMillis()).apply();
    }

    @Test @Config(qualifiers="night") public void followsNightUnlessOverridden(){
        assertTrue(new Appearance(app).dark);
        Appearance.preferences(app).edit().putInt("theme",2).apply();
        assertFalse(new Appearance(app).dark);
    }

    @Test public void launcherModesAndAccents() throws Exception {
        for (int mode : new int[]{2,1,3}) {
            Appearance.preferences(app).edit().putInt("theme",mode).apply();
            if(mode==3) Appearance.preferences(app).edit().putInt("accent",0xffff831a).apply();
            try(ActivityController<Home> ctrl=Robolectric.buildActivity(Home.class).setup()){
                Home home=ctrl.get();
                Appearance a=home.appearance;
                assertEquals(mode!=2,a.dark);
                assertEquals(mode==3,a.bg==Color.BLACK);
                assertEquals(mode==3,a.surface==Color.BLACK);
                if(mode==3) assertTrue(Color.red(a.accent)>Color.green(a.accent));
                assertEquals(a.bg,home.getWindow().getStatusBarColor());
                View root=home.getWindow().getDecorView();
                View action=LabelDockTest.find(root,"Design a PB40 label");
                assertNotNull(action);
                assertEquals(a.bg,((TextView)action).getCurrentTextColor());
                assertEquals(a.bg,((ColorDrawable)((View)action.getParent().getParent()).getBackground()).getColor());
                snapshot(root,mode==3?"amoled":mode==1?"dark":"light");
                View settings=LabelDockTest.find(root,"⚙︎");
                assertTrue(settings.performClick());
                AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
                assertTrue(dialog.isShowing());
                assertEquals("Check for updates",dialog.getListView().getAdapter().getItem(2));
                assertTrue(dialog.getListView().getAdapter().getItem(0).toString().contains(a.name()));
                dialog.dismiss();
                if(mode==3) {
                    home.appearance.palette(home);
                    AlertDialog palette=ShadowAlertDialog.getLatestAlertDialog();
                    assertTrue(palette.isShowing());
                    assertNotNull(LabelDockTest.find(palette.getWindow().getDecorView(),"Gold"));
                    palette.dismiss();
                }
            }
        }
    }

    @Test public void sharedEditorPaletteLeavesPaperWhite() throws Exception {
        Appearance.preferences(app).edit().putInt("theme",3).putInt("accent",0xffff831a).apply();
        for(int stock:new int[]{-1,0}){
            Intent intent=new Intent(app,Label.class).putExtra("stock",stock);
            try(ActivityController<Label> ctrl=Robolectric.buildActivity(Label.class,intent).setup()){
                Label label=ctrl.get();
                assertTrue(label.dark);
                assertEquals(Color.BLACK,label.bg);
                assertEquals(Color.BLACK,label.surface);
                assertEquals(new Appearance(app).accent,label.accent);
                label.input.setText(stock<0?"M3 × 12 mm\nSocket screws":"FRAGILE\nHandle with care");
                assertEquals(Color.WHITE,label.result.bitmap.getPixel(0,0));
                snapshot(label.getWindow().getDecorView(),stock<0?"d30-black":"pb40-black");
            }
        }
    }

    @Test public void accentContrast() {
        for(int mode:new int[]{1,2,3}) for(int color:new int[]{Color.BLACK,Color.WHITE,Color.GREEN,Color.RED,Color.BLUE,0xff123456}){
            Appearance.preferences(app).edit().putInt("theme",mode).putInt("accent",color).apply();
            Appearance a=new Appearance(app);
            double x=Color.luminance(a.accent)+.05,y=Color.luminance(a.bg)+.05;
            assertTrue(Math.max(x,y)/Math.min(x,y)>4.5);
        }
    }

    private static void snapshot(View root,String name)throws Exception{
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400));
        if(System.getProperty("screens")==null)return;
        Bitmap screen=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(screen));
        try(FileOutputStream out=new FileOutputStream(new File(System.getProperty("screens"),name+".png"))){
            screen.compress(Bitmap.CompressFormat.PNG,100,out);
        }
    }
}
