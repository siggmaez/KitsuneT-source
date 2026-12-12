"""Execute the actual nullable slider tint and native sticker sender methods."""
import pathlib, shutil, subprocess, tempfile, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]
def method(file, marker):
 s=(ROOT/'inject/java/cat/narezany/kitsunet'/file).read_text(encoding='utf-8');start=s.index(marker);a=s.index('{',start);n=1;i=a+1
 while n:
  n += (s[i]=='{')-(s[i]=='}');i+=1
 return s[start:i]
class SafetyRuntimeTest(unittest.TestCase):
 @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK required')
 def test_group_overview_keeps_short_settings_visible_below_subpages(self):
  methods = '\n'.join(method('SettingsActivity.java', signature) for signature in (
      'private void showShelfOverview(', 'private void filterSections('))
  harness = '''
import java.util.*;

class View {
    static final int VISIBLE = 0;
    static final int GONE = 8;
    int visibility = VISIBLE;
    void setVisibility(int value) { visibility = value; }
    Object getTag(int key) { return null; }
}
class TextView extends View {
    final String text;
    TextView(String text) { this.text = text; }
    String getText() { return text; }
}
class Column extends ArrayList<View> {
    int getChildCount() { return size(); }
    View getChildAt(int index) { return get(index); }
    void addView(View view, int index) { add(index, view); }
}
class Shelf {
    final String[] sections;
    Shelf(String... sections) { this.sections = sections; }
}
class Version { static final boolean LITE = false; }
class LinearLayout extends View {
    void addView(View view) { }
}

public class Test {
    final int settingsGroup = 3;
    final int LEAD = 1;
    final Column column = new Column();
    final Map<String, View> sectionTargets = new HashMap<>();
    final Shelf feed = new Shelf("Feed", "Dates");
    final Shelf region = new Shelf("Region", "Country");
    final View grid = new View();

    Set<String> smallSections(int from) {
        return new HashSet<>(Arrays.asList("Region", "Country", "Clean links", "Dates"));
    }
    List<Shelf> shelvesOf(int group) {
        return group == 3 ? Arrays.asList(feed, region) : Collections.emptyList();
    }
    boolean inLite(String section) { return true; }
    View shelfGrid(List<Shelf> subpages) {
        if (!subpages.equals(Collections.singletonList(feed))) throw new AssertionError(subpages);
        return grid;
    }
    LinearLayout card() { return new LinearLayout(); }
    View giftRow() { return new View(); }
    View wrap(View view) { return view; }
    View addSection(String title) {
        View heading = new TextView(title);
        sectionTargets.put(title, heading);
        column.add(heading);
        View card = new View();
        column.add(card);
        return card;
    }
''' + methods + '''
    public static void main(String[] args) {
        Test test = new Test();
        View header = new View();
        test.column.add(header);
        View feedCard = test.addSection("Feed");
        View regionCard = test.addSection("Region");
        View countryCard = test.addSection("Country");
        View datesCard = test.addSection("Dates");
        View otherGroupCard = test.addSection("Clean links");
        test.showShelfOverview(1);
        if (test.column.get(0) != header || test.column.get(1) != test.grid
                || test.grid.visibility != View.VISIBLE) throw new AssertionError("Subpage grid hidden");
        for (View visible : Arrays.asList(regionCard, countryCard, test.sectionTargets.get("Region")))
            if (visible.visibility != View.VISIBLE) throw new AssertionError("Inline setting hidden");
        for (View hidden : Arrays.asList(feedCard, datesCard, otherGroupCard))
            if (hidden.visibility != View.GONE) throw new AssertionError("Unrelated setting visible");
    }
}
'''
  self.run_java({'Test.java': harness})

 @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK required')
 def test_home_toggle_keeps_scroll_across_rebuilds_until_navigation(self):
  activity = 'SettingsActivity.java'
  home = method(activity, 'if (homeHero && searchQuery.length() == 0) {')
  self.assertNotIn('restoreScroll(0)', home)
  methods = '\n'.join(method(activity, signature) for signature in (
      'private void rebuild()', 'private void rebuildAt(int scrollY)',
      'private void restoreScroll(', 'private void navigate()'))
  observer = '''
package android.view;
import java.util.ArrayList;

public class ViewTreeObserver {
    public interface OnPreDrawListener { boolean onPreDraw(); }
    private final ArrayList<OnPreDrawListener> listeners = new ArrayList<>();
    public boolean isAlive() { return true; }
    public void addOnPreDrawListener(OnPreDrawListener listener) { listeners.add(listener); }
    public void removeOnPreDrawListener(OnPreDrawListener listener) { listeners.remove(listener); }
    public void draw() {
        for (OnPreDrawListener listener : new ArrayList<>(listeners)) listener.onPreDraw();
    }
}
'''
  harness = '''
import android.view.ViewTreeObserver;

class ScrollView {
    int y;
    final ViewTreeObserver observer = new ViewTreeObserver();
    int getScrollY() { return y; }
    void scrollTo(int x, int y) { this.y = y; }
    ViewTreeObserver getViewTreeObserver() { return observer; }
}
class Fonts { static void applyTree(Object root) {} }
public class Test {
    final Object root = new Object();
    final ScrollView page = new ScrollView();
    ViewTreeObserver.OnPreDrawListener scrollRestoreListener;
    int requestedScrollY;
    boolean keepPages;
    void renderPage() { page.scrollTo(0, 0); }
    void expectAfterLayout(int expected) {
        page.observer.draw();
        if (page.y != expected) throw new AssertionError("Expected " + expected + ", got " + page.y);
    }
''' + methods + '''
    public static void main(String[] args) {
        Test settings = new Test();
        settings.page.scrollTo(0, 340);
        settings.rebuild();
        settings.rebuild();
        settings.expectAfterLayout(340);
        settings.page.scrollTo(0, 180);
        settings.rebuild();
        settings.navigate();
        settings.expectAfterLayout(0);
    }
}
'''
  self.run_java({'android/view/ViewTreeObserver.java': observer, 'Test.java': harness})

 def test_nullable_slider_drawables(self):
  # The Expressive slider builds its own track and handle, so a SeekBar whose
  # drawables are missing (some ROMs return null) can no longer crash tinting.
  slider=method('Expressive.java','    static void slider')
  self.assertNotIn('getProgressDrawable',slider);self.assertNotIn('getThumb',slider)
  self.assertIn('bar.setProgressDrawable(layers)',slider);self.assertIn('bar.setThumb(handle)',slider)
  settings=(ROOT/'inject/java/cat/narezany/kitsunet/SettingsActivity.java').read_text(encoding='utf-8')
  self.assertNotIn('tintSlider',settings);self.assertIn('Expressive.slider(bar',settings)
 @unittest.skipUnless(shutil.which('javac') and shutil.which('java'),'JDK required')
 def test_sticker_sender_only_populates_native_arguments(self):
  source=method('Streaks.java','    static Object sourceFor').replace('X.13GH','Source')+method('Streaks.java','    private static Object constant')
  send=method('Streaks.java','    private static boolean sendOnMain')
  sources={
  'android/content/Context.java':'package android.content;public class Context{public Context getApplicationContext(){return this;}}',
  'Test.java':'''import android.content.Context;import java.lang.reflect.*;
class Diary{static void note(String s){}}class StickerItem{}interface SourceContract{}enum Source implements SourceContract{AUTO_CONSECUTIVE_SA_STICKERS}class Options{}
public class Test{static String SOURCE="AUTO_CONSECUTIVE_SA_STICKERS";static Service service=new Service();static Object messageService(){return service;}static Object blank(Class<?> c){return false;}static Object maybe(Class<?> c){return new Options();}
public static class Service{Object[] args;public void send(Context c,String a,String b,SourceContract source,StickerItem sticker,Options options,String d,String e,String chat,String f,Object g,Object h,boolean flag){args=new Object[]{c,a,b,source,sticker,options,d,e,chat,f,g,h,flag};}}
'''+source+send+'''public static void main(String[] a){if(sourceFor(Object.class)!=null)throw new AssertionError("Unsupported source contract accepted");StickerItem item=new StickerItem();if(!sendOnMain(new Context(),item,"conversation"))throw new AssertionError("Native send failed");Object[] values=service.args;for(int i:new int[]{1,2,6,7,9,10,11})if(values[i]!=null)throw new AssertionError("Unrelated argument populated: "+i);if(values[4]!=item || !"conversation".equals(values[8]) || !Boolean.FALSE.equals(values[12]))throw new AssertionError("Sender payload differs from native call");}}'''}
  self.run_java(sources)
 def run_java(self,sources):
  with tempfile.TemporaryDirectory() as d:
   root=pathlib.Path(d);files=[]
   __import__("android_doubles").with_mod(sources)
   for name,content in sources.items():
    p=root/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(content,encoding='utf-8');files.append(str(p))
   subprocess.run(['javac','-source','8','-target','8','-encoding','UTF-8','-d',d,*files],check=True,capture_output=True)
   subprocess.run(['java','-cp',d,'Test'],check=True,capture_output=True)

