package com.acerting.jibwing;

import java.nio.ByteBuffer;

/** Copies the visible YUV420 planes into the NV21 layout required by JPEG encoding. */
final class Yuv {
    static byte[] nv21(ByteBuffer[] planes, int[] rowStrides, int[] pixelStrides,
                       int left, int top, int width, int height) {
        if (planes.length != 3 || rowStrides.length != 3 || pixelStrides.length != 3
                || left < 0 || top < 0 || width <= 0 || height <= 0
                || ((left | top | width | height) & 1) != 0)
            throw new IllegalArgumentException("YUV420 needs three planes and an even, positive crop");
        int lumaSize = Math.multiplyExact(width, height);
        byte[] pixels = new byte[Math.addExact(lumaSize, lumaSize / 2)];
        for (int plane = 0; plane < 3; plane++) {
            ByteBuffer data = planes[plane].duplicate();
            int shift = plane == 0 ? 0 : 1;
            int columns = width >> shift, rows = height >> shift;
            int pixelStride = pixelStrides[plane], rowStride = rowStrides[plane];
            if (pixelStride < 1 || rowStride < 1)
                throw new IllegalArgumentException("YUV plane strides must be positive");
            int rowBytes = Math.addExact(Math.multiplyExact(columns - 1, pixelStride), 1);
            long horizontal = (long) (left >> shift) * pixelStride;
            long start = data.position() + (long) (top >> shift) * rowStride + horizontal;
            long end = start + (long) (rows - 1) * rowStride + rowBytes;
            if (horizontal + rowBytes > rowStride || start < 0 || end > data.limit())
                throw new IllegalArgumentException("YUV plane does not contain the requested crop");
            int outputStride = plane == 0 ? 1 : 2;
            int outputStart = plane == 0 ? 0 : lumaSize + (plane == 1 ? 1 : 0);
            byte[] row = pixelStride == 1 && outputStride == 1 ? null : new byte[rowBytes];
            for (int y = 0; y < rows; y++) {
                data.position((int) (start + (long) y * rowStride));
                int target = outputStart + y * width;
                if (row == null) {
                    data.get(pixels, target, columns);
                } else {
                    data.get(row);
                    for (int x = 0; x < columns; x++)
                        pixels[target + x * outputStride] = row[x * pixelStride];
                }
            }
        }
        return pixels;
    }
}
