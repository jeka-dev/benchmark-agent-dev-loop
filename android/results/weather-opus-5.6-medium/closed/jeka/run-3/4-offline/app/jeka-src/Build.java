import dev.jeka.core.tool.JkPreInit;
import dev.jeka.core.tool.KBean;
import dev.jeka.plugins.android.AndroidKBean;

class Build extends KBean {

    /**
     * Reads the password of release.jks from the environment. A reference in jeka.properties would make every
     * command fail when the variable is missing, whereas only the release builds need it.
     */
    @JkPreInit
    private static void releasePassword(AndroidKBean android) {
        android.release.storePassword = System.getenv("WEATHER_PASSWORD");
    }
}
