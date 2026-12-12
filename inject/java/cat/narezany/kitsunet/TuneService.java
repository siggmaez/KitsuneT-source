package cat.narezany.kitsunet;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;

public final class TuneService extends Service {
    private static final String CHANNEL = "kitsunet_music";
    private static final int ID = 0x4D7573;
    private static final String ACT = "cat.narezany.kitsunet.music.";
    private static volatile TuneService running;
    private MediaSession session;
    private String coverOf;
    private Bitmap cover;
    private boolean foreground;
    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            TunePlayer.pause();
        }
    };

    static void start(Context context) {
        try {
            Intent intent = new Intent(context, TuneService.class);
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent);
            else context.startService(intent);
        } catch (Throwable error) {
            Diary.note("music service: " + error);
        }
    }

    static void refresh() {
        TuneService service = running;
        if (service != null) service.show();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            MediaSession created = new MediaSession(this, "KitsuneT");
            created.setCallback(new MediaSession.Callback() {
                @Override
                public void onPlay() {
                    TunePlayer.resume();
                }

                @Override
                public void onPause() {
                    TunePlayer.pause();
                }

                @Override
                public void onSkipToNext() {
                    TunePlayer.next();
                }

                @Override
                public void onSkipToPrevious() {
                    TunePlayer.previous();
                }

                @Override
                public void onSeekTo(long position) {
                    TunePlayer.seek(position);
                }

                @Override
                public void onStop() {
                    TunePlayer.stop();
                }
            });
            created.setActive(true);
            session = created;
        } catch (Throwable error) {
            Diary.note("music session: " + error);
        }
        running = this;
        try {
            registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (action != null && action.startsWith(ACT)) {
            switch (action.substring(ACT.length())) {
                case "toggle": TunePlayer.toggle(); break;
                case "next": TunePlayer.next(); break;
                case "previous": TunePlayer.previous(); break;
                case "stop":
                    TunePlayer.stop();
                    ensureStopped();
                    return START_NOT_STICKY;
                default: break;
            }
        }
        show();
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = null;
        try {
            unregisterReceiver(noisy);
        } catch (Throwable ignored) {
        }
        MediaSession current = session;
        session = null;
        if (current != null) {
            try {
                current.release();
            } catch (Throwable ignored) {
            }
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private PendingIntent action(String name, int code) {
        Intent intent = new Intent(this, TuneService.class).setAction(ACT + name);
        return PendingIntent.getService(this, code, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static android.graphics.drawable.Icon glyph(int id) {
        return android.graphics.drawable.Icon.createWithResource("android", id);
    }

    private void ensureChannel(NotificationManager manager) {
        if (manager != null && Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, Local.of("Музыка"), NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        }
    }

    private void ensureStopped() {
        if (!foreground && Build.VERSION.SDK_INT >= 26) {
            try {
                NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                ensureChannel(manager);
                Notification minimal = new Notification.Builder(this, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_media_play)
                        .setContentTitle(Local.of("Музыка"))
                        .build();
                if (Build.VERSION.SDK_INT >= 29) startForeground(ID, minimal, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                else startForeground(ID, minimal);
                foreground = true;
            } catch (Throwable ignored) {
            }
        }
        if (foreground) {
            try {
                stopForeground(true);
            } catch (Throwable ignored) {
            }
        }
        foreground = false;
        stopSelf();
    }

    private void show() {
        if (running != this) return;
        final Tune tune = TunePlayer.current();
        if (tune == null) {
            ensureStopped();
            return;
        }
        boolean playing = TunePlayer.playing() || TunePlayer.loading();
        if (tune.cover != null && !tune.cover.equals(coverOf)) {
            coverOf = tune.cover;
            cover = Covers.cached(tune.cover);
            if (cover == null) Covers.get(tune.cover, picture -> {
                if (running == TuneService.this && tune.cover.equals(coverOf)) {
                    cover = picture;
                    show();
                }
            });
        }
        Bitmap art = cover != null && !cover.isRecycled() ? cover : null;
        MediaSession currentSession = session;
        if (currentSession != null) {
            try {
                MediaMetadata.Builder meta = new MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_TITLE, tune.title == null ? "" : tune.title)
                        .putString(MediaMetadata.METADATA_KEY_ARTIST, tune.line())
                        .putLong(MediaMetadata.METADATA_KEY_DURATION, TunePlayer.duration());
                if (art != null) meta.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art);
                currentSession.setMetadata(meta.build());
                long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SKIP_TO_PREVIOUS;
                if (TunePlayer.hasNext()) actions |= PlaybackState.ACTION_SKIP_TO_NEXT;
                currentSession.setPlaybackState(new PlaybackState.Builder().setActions(actions)
                        .setState(TunePlayer.loading() ? PlaybackState.STATE_BUFFERING : TunePlayer.playing() ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                                TunePlayer.position(), TunePlayer.playing() ? 1f : 0f).build());
            } catch (Throwable error) {
                Diary.note("music session update: " + error);
            }
        }

        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager == null) return;
        ensureChannel(manager);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (open != null) builder.setContentIntent(PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        builder.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(tune.title)
                .setContentText(tune.line())
                .setLargeIcon(art)
                .setOngoing(TunePlayer.playing())
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setDeleteIntent(action("stop", 5))
                .addAction(new Notification.Action.Builder(glyph(android.R.drawable.ic_media_previous), Local.of("Назад"), action("previous", 2)).build())
                .addAction(new Notification.Action.Builder(glyph(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play), playing ? Local.of("Пауза") : Local.of("Играть"), action("toggle", 3)).build())
                .addAction(new Notification.Action.Builder(glyph(android.R.drawable.ic_media_next), Local.of("Дальше"), action("next", 4)).build());
        if (currentSession != null) {
            builder.setStyle(new Notification.MediaStyle().setMediaSession(currentSession.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        }
        if (Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        Notification notification = builder.build();
        try {
            if (playing || !foreground) {
                if (Build.VERSION.SDK_INT >= 29) startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                else startForeground(ID, notification);
                foreground = true;
            }
            if (!playing) {
                stopForeground(STOP_FOREGROUND_DETACH);
                foreground = false;
                manager.notify(ID, notification);
            }
        } catch (Throwable error) {
            Diary.note("music notification: " + error);
        }
    }
}
