package local.tvhome;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class OrderTest {
    public static void main(String[] a) {
        List<String> defaults = Arrays.asList("yt", "net");
        List<String> none = Collections.emptyList();
        // first run: default rank, unknown apps after, by name
        check(Order.sort(Arrays.asList("zed/.A", "net/.A", "abc/.A", "yt/.A"), none, defaults), "yt/.A", "net/.A", "abc/.A", "zed/.A");
        // saved order wins; uninstalled saved apps drop out; a new app lands after the saved ones
        check(Order.sort(Arrays.asList("yt/.A", "net/.A", "new/.A"), Arrays.asList("net/.A", "gone/.A", "yt/.A"), defaults), "net/.A", "yt/.A", "new/.A");
        System.out.println("OrderTest ok");
    }
    static void check(List<String> got, String... want) {
        if (!got.equals(Arrays.asList(want))) throw new AssertionError(got + " != " + Arrays.asList(want));
    }
}
