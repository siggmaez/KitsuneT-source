package cat.narezany.kitsunet;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Covers {
    private Covers() {}

    interface Got {
        void got(Bitmap picture);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };
    private static final Map<String, List<Got>> waiting = new HashMap<>();
    private static final int TAG = 0x7e0c0a01;

    static Bitmap cached(String url) {
        return url == null ? null : cache.get(url);
    }

    static void get(final String url, final Got got) {
        if (url == null || url.isEmpty()) {
            got.got(null);
            return;
        }
        Bitmap have = cache.get(url);
        if (have != null) {
            got.got(have);
            return;
        }
        synchronized (waiting) {
            List<Got> list = waiting.get(url);
            if (list != null) {
                list.add(got);
                return;
            }
            list = new ArrayList<>();
            list.add(got);
            waiting.put(url, list);
        }
        Net.away("cover", () -> {
            Bitmap picture = null;
            try {
                byte[] raw = url.startsWith(Badges.SERVER) ? Net.bytes(url) : OnlineMusic.fetch(url, null, null, null);
                if (raw == null) throw new IllegalStateException("no picture");
                BitmapFactory.Options size = new BitmapFactory.Options();
                size.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(raw, 0, raw.length, size);
                int sample = 1;
                while (size.outWidth / (sample * 2) >= 512) sample *= 2;
                BitmapFactory.Options real = new BitmapFactory.Options();
                real.inSampleSize = sample;
                picture = BitmapFactory.decodeByteArray(raw, 0, raw.length, real);
                if (picture == null && android.os.Build.VERSION.SDK_INT >= 28) {
                    try {
                        picture = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(raw)),
                                (decoder, info, source) -> {
                                    decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                                    int w = info.getSize().getWidth();
                                    if (w > 512) decoder.setTargetSize(512, Math.max(1, info.getSize().getHeight() * 512 / w));
                                });
                    } catch (Throwable error) {
                        Diary.detail("cover heic: " + error);
                    }
                }
                if (picture != null) cache.put(url, picture);
            } catch (Throwable error) {
                Diary.detail("cover: " + error);
            }
            final Bitmap done = picture;
            final List<Got> list;
            synchronized (waiting) {
                list = waiting.remove(url);
            }
            MAIN.post(() -> {
                if (list != null) for (Got one : list) one.got(done);
            });
        });
    }

    static void into(final ImageView view, final String url) {
        view.setTag(TAG, url);
        Bitmap have = cached(url);
        if (have != null) {
            view.setImageBitmap(have);
            return;
        }
        view.setImageDrawable(null);
        get(url, picture -> {
            if (picture != null && url != null && url.equals(view.getTag(TAG))) view.setImageBitmap(picture);
        });
    }
}
