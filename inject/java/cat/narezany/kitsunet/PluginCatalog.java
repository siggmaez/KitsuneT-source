package cat.narezany.kitsunet;
import android.content.Context;
import java.net.URI;

/**
 * The plugin store's catalogue: KitsuneT's Cloudflare Worker, which keeps every plugin with a
 * reviewed mark on each version. The mod lists only reviewed versions; unreviewed ones are in
 * KitsuStore, for those who chose to see them.
 */
final class PluginCatalog {
    private PluginCatalog() {}
    /** KitsuneT's Worker (the same address as CloudShown.URL_BASE, kept here so the catalogue stands alone). */
    static final String WORKER="https://kitsunet-badges.sonic-nurali.workers.dev";
    private static final String DEFAULT=WORKER+"/plugins?verified=1";
    /** The old server's catalogue: a saved address that is this one now means the Worker. */
    private static final String OLD=Badges.SERVER+"/plugins";
    static String endpoint(Context context){
        android.content.SharedPreferences prefs=context.getSharedPreferences("kitsunet_store",0);
        if(prefs.contains("catalog_enabled")&&!prefs.getBoolean("catalog_enabled",true))return "";
        String address=prefs.getString("catalog",null);
        return address==null||address.isEmpty()||address.equals(OLD)?DEFAULT:address;
    }
    static void endpoint(Context context,String address)throws Exception{
        address=address.trim();if(!address.isEmpty())https(address);
        context.getSharedPreferences("kitsunet_store",0).edit().putString("catalog",address)
                .putBoolean("catalog_enabled",!address.isEmpty()).apply();
    }
    static String resolve(String base,String path)throws Exception{
        if(path==null||path.isEmpty())throw new Exception(Local.of("Нет ссылки на файл плагина"));
        // our own server answers under a prefix and names its files from the
        // prefix down, the way 1.x read them
        if(path.startsWith("/")&&!path.startsWith("//")&&base.startsWith(Badges.SERVER+"/"))return https(Badges.SERVER+path);
        return https(new URI(https(base)).resolve(path).toString());
    }
    static String https(String address)throws Exception{
        if(address.length()>2048)throw new Exception(Local.of("Слишком длинный адрес каталога"));
        URI uri=new URI(address);
        if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||uri.getFragment()!=null)throw new Exception(Local.of("Каталог и файлы должны использовать HTTPS без логина в адресе"));
        return uri.toString();
    }
    static boolean id(String id){return id!=null&&id.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,79}");}
    static boolean digest(String digest){return digest!=null&&digest.matches("[a-fA-F0-9]{64}");}
}
