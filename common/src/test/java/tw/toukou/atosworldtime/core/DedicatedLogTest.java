package tw.toukou.atosworldtime.core;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import org.apache.logging.log4j.LogManager;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

public final class DedicatedLogTest {
    @Test
    public void writesAndFlushesIndependentLogOnStop() throws Exception {
        File directory = new File("build/test-dedicated-log-" + System.nanoTime());
        DedicatedLog log = new DedicatedLog(directory, LogManager.getLogger("DedicatedLogTest"));
        log.start();
        log.info("first diagnostic message");
        log.warn("second diagnostic message");
        log.stop();

        File output = new File(directory, "ATOSWorldTime.log");
        assertTrue(output.isFile());
        String text = new String(Files.readAllBytes(output.toPath()), Charset.forName("UTF-8"));
        assertTrue(text.contains("[INFO] first diagnostic message"));
        assertTrue(text.contains("[WARN] second diagnostic message"));
        assertTrue(text.contains("Dedicated log stopping."));
    }
}
