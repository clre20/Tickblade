package clre20.tickBlade.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * 後台訊息：messages.yml 的 console.* 。
 * 伺服器上的 messages.yml 還沒載入時（例如正在讀設定檔），改用插件內建的預設 messages.yml，
 * 所以任何時候都不需要在程式碼裡寫死文字。變數寫法 {name}。
 */
public final class ConsoleText {

    private static volatile ConfigurationSection loaded;
    private static volatile YamlConfiguration defaults = new YamlConfiguration();

    private ConsoleText() {
    }

    /** onEnable 一開始呼叫：讀入內建的預設訊息。 */
    public static void init(JavaPlugin plugin) {
        try (InputStream in = plugin.getResource("messages.yml")) {
            if (in != null) {
                defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
            // 讀不到內建檔時只顯示鍵名
        }
    }

    /** 伺服器上的 messages.yml 載入後呼叫。 */
    public static void bind(ConfigurationSection messages) {
        loaded = messages;
    }

    /** console.* 的後台訊息。 */
    public static String t(String key, Object... vars) {
        return text("console." + key, vars);
    }

    /** messages.yml 任意路徑的文字（給拿不到訊息管理器的地方用）。 */
    public static String text(String path, Object... vars) {
        ConfigurationSection m = loaded;
        String s = m == null ? null : m.getString(path);
        if (s == null) {
            s = defaults.getString(path, path);
        }
        for (int i = 0; i + 1 < vars.length; i += 2) {
            s = s.replace("{" + vars[i] + "}", String.valueOf(vars[i + 1]));
        }
        return s;
    }
}
