package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;

public class PhotoDurationTest {
    @Test public void acceptsDecimalCommaAndPreservesMilliseconds(){
        assertEquals(1250,ClipPanel.millis(" 1,25 "));
        assertEquals(500,ClipPanel.millis(".5"));
        for(long ms:new long[]{100,101,999,1000,3456,30000,600000})
            assertEquals(ms,ClipPanel.millis(ClipPanel.seconds(ms)));
    }
    @Test public void rejectsIncompleteOrUnrepresentableDurations(){
        for(String bad:new String[]{""," ",",",".","-1","1.2.3","1.2345","0","0,099","600.001","1e2","NaN","9999999999999999999"})
            assertEquals(bad,-1,ClipPanel.millis(bad));
    }
}
