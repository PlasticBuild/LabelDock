package com.plasticbuild.pb40print;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.print.PrintAttributes;
import android.print.PrintAttributes.MediaSize;
import java.nio.ByteBuffer;
import java.util.Random;
import java.util.zip.Adler32;
import java.util.zip.Inflater;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Pb40Test {
    private static Bitmap paper(int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.WHITE);
        return bitmap;
    }

    @Test public void directStockMatchesAndroidPrintingInEitherPageOrientation() {
        MediaSize[] media = {
            new MediaSize("4x6", "4 × 6 in", 4000, 6000),
            new MediaSize("100x150", "100 × 150 mm", 3937, 5906),
            new MediaSize("4x4", "4 × 4 in", 4000, 4000),
            new MediaSize("3x2", "3 × 2 in", 3000, 2000),
            new MediaSize("2x1", "2 × 1 in", 2000, 1000)
        };
        assertEquals(media.length, Stock.NAMES.length);
        assertEquals(media.length, Stock.DOTS.length);
        for (int i = 0; i < media.length; i++) {
            for (MediaSize m : new MediaSize[] { media[i].asPortrait(), media[i].asLandscape() }) {
                PrintAttributes attributes = new PrintAttributes.Builder().setMediaSize(m).build();
                assertArrayEquals(m.getId(), LabelRaster.labelSize(attributes), Stock.DOTS[i]);
            }
        }
    }

    @Test public void smartCropPadsInkClampsEdgesAndKeepsBlankPages() {
        Bitmap page = paper(100, 200);
        assertEquals(LabelRaster.full(), LabelRaster.smartCrop(page));
        page.setPixel(20, 50, Color.BLACK);
        page.setPixel(79, 149, Color.BLACK);
        assertEquals(new RectF(.17f, .235f, .83f, .765f), LabelRaster.smartCrop(page));
        page.setPixel(1, 0, Color.BLACK);
        page.setPixel(99, 198, Color.BLACK);
        assertEquals(LabelRaster.full(), LabelRaster.smartCrop(page));
    }

    @Test public void manualPreviewExcludesOtherHalfOfPageAndPreservesInset() {
        Bitmap page = paper(120, 60);
        page.eraseColor(Color.BLACK);
        for (int y = 0; y < 60; y++) {
            for (int x = 60; x < 120; x++) page.setPixel(x, y, Color.RED);
        }
        RectF manual = new RectF(.5f, 0, 1, 1);
        RectF crop = LabelRaster.selectCrop(null, JobOptions.MANUAL, manual);
        assertEquals(manual, crop);
        assertEquals(LabelRaster.full(), LabelRaster.selectCrop(null, JobOptions.FULL_PAGE, manual));
        Bitmap label = paper(100, 100);
        LabelRaster.paintPreview(new Canvas(label), page, crop, 0, new RectF(0, 0, 100, 100), 8);
        assertEquals(Color.WHITE, label.getPixel(7, 50));
        assertEquals(Color.RED, label.getPixel(12, 50));
        assertEquals(Color.RED, label.getPixel(88, 50));
        assertEquals(Color.WHITE, label.getPixel(50, 92));
    }

    @Test public void rotationUsesCroppedShapeAndHonorsExplicitTurns() {
        int[] stock = Stock.DOTS[0];
        int auto = JobOptions.AUTO_ROTATE;
        assertEquals(0, AutoRotation.resolve(auto, LabelRaster.full(), 600, 900, stock, -1));
        RectF landscape = new RectF(0, 0, 1, .4f);
        assertEquals(1, AutoRotation.resolve(auto, landscape, 600, 900, stock, -1));
        assertEquals(3, AutoRotation.resolve(auto, landscape, 600, 900, stock, 3));
        assertEquals(2, AutoRotation.resolve(auto, LabelRaster.full(), 600, 900, stock, 2));
        for (int turn = 0; turn < 4; turn++) {
            assertEquals(turn, AutoRotation.resolve(turn, landscape, 600, 900, stock, 3));
        }
    }

    @Test public void directDesignStartsAtOppositeEndWithoutMirroring() {
        Bitmap design = paper(10, 3);
        design.setPixel(0, 0, Color.BLACK);
        design.setPixel(8, 1, Color.BLACK);
        design.setPixel(2, 2, Color.BLACK);
        Bitmap raster = Direct.orient(design);
        assertEquals(10, raster.getWidth());
        assertEquals(3, raster.getHeight());
        // x=7, x=1, x=9. Every scanline has six trailing white bits.
        assertArrayEquals(new byte[] {1, 0, 64, 0, 0, 64}, LabelRaster.packDots(raster));
    }

    @Test public void packDotsUsesHighBitFirstAndStartsEachRowOnAByteBoundary() {
        Bitmap label = paper(9, 2);
        label.setPixel(0, 0, Color.BLACK);
        label.setPixel(7, 0, Color.BLACK);
        label.setPixel(8, 0, Color.BLACK);
        label.setPixel(3, 1, Color.rgb(189, 189, 189));
        label.setPixel(4, 1, Color.rgb(190, 190, 190));
        assertArrayEquals(new byte[] {(byte) 0x81, (byte) 0x80, 16, 0}, LabelRaster.packDots(label));
    }

    @Test public void framesRoundTripForAllStocksWithBigEndianLengthsAndAdlerTrailer() throws Exception {
        Random random = new Random(40);
        for (int[] size : Stock.DOTS) {
            int rowBytes = (size[0] + 7) / 8;
            byte[] dots = new byte[rowBytes * size[1]];
            random.nextBytes(dots);
            byte[] frame = Pb40Protocol.rasterFrame(dots, rowBytes, size[1]);
            ByteBuffer header = ByteBuffer.wrap(frame);
            assertEquals(0x1f00, header.getShort());
            assertEquals(rowBytes, header.getShort());
            assertEquals(size[1], header.getShort());
            assertEquals(header.capacity() - 10, header.getInt());
            Adler32 checksum = new Adler32();
            checksum.update(dots);
            assertEquals((int) checksum.getValue(), header.getInt(frame.length - 4));
            Inflater inflater = new Inflater(true);
            try {
                inflater.setInput(frame, 10, frame.length - 10);
                ByteBuffer decoded = ByteBuffer.allocate(dots.length + 1);
                assertEquals(dots.length, inflater.inflate(decoded.array()));
                assertTrue(inflater.finished());
                assertEquals(4, inflater.getRemaining());
                assertArrayEquals(dots, java.util.Arrays.copyOf(decoded.array(), dots.length));
            } finally {
                inflater.end();
            }
        }
    }

    @Test public void invalidFrameDimensionsAreRejectedBeforePrinting() {
        assertThrows(IllegalArgumentException.class,
                () -> Pb40Protocol.rasterFrame(new byte[106], 106, 1));
        assertThrows(IllegalArgumentException.class,
                () -> Pb40Protocol.rasterFrame(new byte[3201], 1, 3201));
        assertThrows(IllegalArgumentException.class,
                () -> Pb40Protocol.rasterFrame(new byte[7], 2, 4));
    }
}
