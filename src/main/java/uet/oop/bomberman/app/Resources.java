package uet.oop.bomberman.app;

import java.io.FileNotFoundException;
import java.net.URL;

final class Resources {
    private Resources() {}

    static URL url(String path) throws FileNotFoundException {
        URL url = Resources.class.getResource(path);
        if (url == null) throw new FileNotFoundException("missing resource " + path);
        return url;
    }
}
