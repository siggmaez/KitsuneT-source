package cat.narezany.kitsunet;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

final class CommentProof {
    private CommentProof() {}

    static final String VIDEO = "7705493180019494157";
    private static final int LOOKS = 4;
    private static final AtomicBoolean busy = new AtomicBoolean();

    static boolean available() {
        try {
            return Kitsune.context() != null && NativeComment.available();
        } catch (Throwable ignored) {
            return false;
        }
    }

    interface Done { void done(boolean proved, String said); }

    static void start(final Done done) {
        final String uid = Account.liveId();
        if (uid == null) {
            tell(done, false, Text.PROVE_NO_ACCOUNT);
            return;
        }
        if (!busy.compareAndSet(false, true)) {
            tell(done, false, Text.PROVE_AUTO_BUSY);
            return;
        }
        Net.away("proof: comment", () -> {
            boolean proved = false;
            String said = Text.PROVE_AUTO_STOPPED;
            String cid = null;
            try {
                if (Proof.proved()) {
                    proved = true;
                    said = Text.PROVE_OK;
                    return;
                }
                String code = code();
                if (code.length() == 0) {
                    said = Text.PROVE_AUTO_NO_CODE;
                    return;
                }
                cid = NativeComment.publish(VIDEO, "KitsuneT " + code);
                for (int look = 0; look < LOOKS && !proved && uid.equals(Account.liveId()); look++) {
                    Thread.sleep(look == 0 ? 2500L : 6000L);
                    proved = check(cid);
                }
                said = proved ? Text.PROVE_OK : Text.PROVE_AUTO_NOT_FOUND;
            } catch (Throwable error) {
                Diary.note("proof by comment: " + error);
            } finally {
                if (cid != null) {
                    try {
                        NativeComment.delete(cid);
                    } catch (Throwable error) {
                        Diary.note("proof comment delete: " + error);
                    }
                }
                busy.set(false);
                Diary.note("proof by comment: " + (proved ? "proved" : said));
                tell(done, proved, said);
            }
        });
    }

    private static String code() throws InterruptedException {
        String have = Proof.waiting();
        if (have.length() > 0) return have;
        final CountDownLatch answered = new CountDownLatch(1);
        Proof.want((ok, trouble) -> answered.countDown());
        answered.await(25, TimeUnit.SECONDS);
        return Proof.waiting();
    }

    private static boolean check(String cid) throws InterruptedException {
        final CountDownLatch answered = new CountDownLatch(1);
        final boolean[] ok = {false};
        Proof.check("", cid, (proved, trouble) -> {
            ok[0] = proved;
            answered.countDown();
        });
        answered.await(40, TimeUnit.SECONDS);
        return ok[0];
    }

    private static void tell(final Done done, final boolean proved, final String said) {
        if (done == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> done.done(proved, said));
    }
}
