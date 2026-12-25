package com.plasticbuild.pb40print;

import static org.junit.Assert.*;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import org.robolectric.shadow.api.Shadow;
import org.junit.Assume;
import android.view.View;
import android.widget.*;
import java.io.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, shadows={PdfReviewTest.DesktopPdf.class, PdfReviewTest.DesktopPage.class}, manifest=Config.NONE, qualifiers="w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PdfReviewTest {
    // Robolectric lacks Android's native PDF engine. Decode this test document
    // with Poppler and use the real app's page matrices, crop logic and UI.
    @Implements(PdfRenderer.class)
    public static class DesktopPdf {
        Bitmap[] images;
        @Implementation protected void __constructor__(ParcelFileDescriptor fd) throws Exception {
            File folder = java.nio.file.Files.createTempDirectory("pb40-pdf").toFile();
            File file = new File(folder, "input.pdf");
            try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(fd)) {
                java.nio.file.Files.copy(in, file.toPath());
            }
            Process process = new ProcessBuilder("pdftoppm", "-png", "-r", "203",
                    file.getAbsolutePath(), new File(folder,"page").getAbsolutePath()).start();
            assertEquals(0,process.waitFor());
            File[] rendered = folder.listFiles((dir,name) -> name.endsWith(".png"));
            java.util.Arrays.sort(rendered);
            images = new Bitmap[rendered.length];
            for (int i=0; i<images.length; ++i) {
                images[i]=BitmapFactory.decodeFile(rendered[i].getAbsolutePath());
                rendered[i].delete();
            }
            file.delete();
            folder.delete();
        }
        @Implementation protected int getPageCount() { return images.length; }
        @Implementation protected PdfRenderer.Page openPage(int index) {
            PdfRenderer.Page page=Shadow.newInstanceOf(PdfRenderer.Page.class);
            DesktopPage nativePage=Shadow.extract(page);
            nativePage.bitmap=images[index];
            return page;
        }
        @Implementation protected void close() {}
    }

    @Implements(PdfRenderer.Page.class)
    public static class DesktopPage {
        Bitmap bitmap;
        @Implementation protected int getWidth(){return bitmap.getWidth();}
        @Implementation protected int getHeight(){return bitmap.getHeight();}
        @Implementation protected void render(Bitmap dest, Rect clip, Matrix matrix, int type) {
            Canvas canvas=new Canvas(dest);
            if(clip!=null) canvas.clipRect(clip);
            canvas.drawBitmap(bitmap,matrix,null);
        }
        @Implementation protected void close() {}
    }

    @Test public void twoPagesFromPrivateFile() throws Exception {
        try {
            new ProcessBuilder("pdftoppm", "-v").start().waitFor();
        } catch (IOException e) {
            Assume.assumeNoException("Install Poppler to run this integration test",e);
        }
        Context context=RuntimeEnvironment.getApplication();
        File f=File.createTempFile("test-label-", ".pdf",context.getCacheDir());
        try (RasterPdfWriter doc=new RasterPdfWriter(f,2,new int[]{612,792})) {
            for(int i=0;i<2;i++){
                Bitmap image=Bitmap.createBitmap(612,792,Bitmap.Config.ARGB_8888); image.eraseColor(Color.WHITE); Canvas canvas=new Canvas(image);
                Paint p=new Paint();
                p.setTextSize(19);
                canvas.drawText("LabelDock   /   PARCEL  0"+(i+1),55,90,p);
                p.setTextSize(12);
                canvas.drawText("PlasticBuild    •    Sample label",55,118,p);
                for(int x=55;x<300;x+=6)
                    canvas.drawRect(x,370,x+1+x%5,420,p);
                doc.addPage(image);
            }
            doc.finish();
        }
        try (PdfRenderer pdf=LabelRaster.open(f); PdfRenderer.Page page=pdf.openPage(0)) {
            assertEquals(2,pdf.getPageCount());
            RectF crop=LabelRaster.selectCrop(page,JobOptions.SMART,LabelRaster.full());
            assertTrue(crop.width() < .6f && crop.height() < .65f);
            Bitmap b=Direct.renderPage(page,Stock.DOTS[0],JobOptions.SMART,null,JobOptions.AUTO_ROTATE);
            assertEquals(812,b.getWidth());
            assertEquals(1218,b.getHeight());
            assertNotEquals(LabelRaster.full(), LabelRaster.smartCrop(b));
        }
        Intent intent=CropActivity.direct(context,f,0);
        try (ActivityController<CropActivity> ctrl=Robolectric.buildActivity(CropActivity.class,intent)) {
            CropActivity review=ctrl.get();
            review.setTheme(android.R.style.Theme_Material_Light_NoActionBar);
            ctrl.setup();
            assertFalse(review.isFinishing());
            for(int i=0;i<100;i++) {
                Thread.sleep(30);
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                if(Shadows.shadowOf(review.getWindow().getDecorView()).innerText().contains("Page 1 of 2")) break;
            }
            View root=review.getWindow().getDecorView();
            String text=Shadows.shadowOf(root).innerText();
            assertTrue(text,text.contains("Page 1 of 2"));
            assertTrue(text,text.contains("Send all 2 pages to PB40"));
            assertTrue(LabelPrintService.pendingReview().isEmpty());
            if(System.getProperty("screens")!=null) {
                Bitmap screen=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
                root.draw(new Canvas(screen));
                try(FileOutputStream out=new FileOutputStream(new File(System.getProperty("screens"),"pdf.png"))) {
                    screen.compress(Bitmap.CompressFormat.PNG,100,out);
                }
            }
        } finally {
            f.delete();
        }
    }
}
