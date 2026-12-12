package cat.narezany.kitsunet;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;

/**
 * Asked before a downloaded update is handed to Android's installer, which only says
 * "app not installed". What would be refused is said here in words.
 */
final class UpdatePackage {
    private UpdatePackage() {}

    /** Returns quietly when the file can go over the installed app; throws with the reason when not. */
    static void check(Context context, File file) throws Exception {
        PackageManager packages = context.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo next = packages.getPackageArchiveInfo(file.getAbsolutePath(), flags);
        if (next == null) throw new IOException(Local.of("Файл обновления повреждён. Скачайте его ещё раз."));
        if (!context.getPackageName().equals(next.packageName))
            throw new IOException(Local.of("Это обновление другого приложения."));
        PackageInfo now = packages.getPackageInfo(context.getPackageName(), flags);
        if (code(next) < code(now))
            throw new IOException(Local.of("Обновление старее того, что установлено."));
        if (Build.VERSION.SDK_INT >= 24 && next.applicationInfo != null
                && next.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT)
            throw new IOException(Local.of("Этой версии нужен более новый Android."));
        HashSet<Signature> ours = signers(now);
        HashSet<Signature> theirs = signers(next);
        // some Android versions do not read the signature of a file: then the installer decides
        if (!theirs.isEmpty() && !ours.isEmpty() && !ours.equals(theirs))
            throw new IOException(Local.of("Обновление подписано другим ключом. Поверх текущей версии оно не встанет."));
    }

    private static long code(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private static HashSet<Signature> signers(PackageInfo info) {
        Signature[] list = Build.VERSION.SDK_INT < 28 ? info.signatures
                : info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
        return list == null ? new HashSet<Signature>() : new HashSet<Signature>(Arrays.asList(list));
    }
}
