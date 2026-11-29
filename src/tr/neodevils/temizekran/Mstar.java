package tr.neodevils.temizekran;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

final class Mstar {
    static final int TYPE_TV = 1;
    static final int TYPE_RADIO = 2;

    private static Object ch;
    private static Class<?> chClass;
    private static Object cmn;
    private static Class<?> cmnClass;

    static final class Program {
        String name;
        int number;
        int type;
    }

    static synchronized boolean available() {
        if (ch != null) {
            return true;
        }
        try {
            chClass = Class.forName("com.mstar.android.tv.TvChannelManager");
            cmnClass = Class.forName("com.mstar.android.tv.TvCommonManager");
            ch = chClass.getMethod("getInstance").invoke(null);
            cmn = cmnClass.getMethod("getInstance").invoke(null);
            return ch != null && cmn != null;
        } catch (Throwable th) {
            ch = null;
            return false;
        }
    }

    private static int constant(String name) throws Exception {
        return cmnClass.getField(name).getInt(null);
    }

    private static int currentSource() throws Exception {
        return ((Integer) cmnClass.getMethod("getCurrentTvInputSource").invoke(cmn)).intValue();
    }

    private static void setSource(int source) throws Exception {
        cmnClass.getMethod("setInputSource", Integer.TYPE).invoke(cmn, source);
    }

    static void ensureDtvSource() throws Exception {
        int dtv = constant("INPUT_SOURCE_DTV");
        if (currentSource() != dtv) {
            setSource(dtv);
        }
    }

    static void ensureOffSource() throws Exception {
        if (!available()) {
            return;
        }
        int src = currentSource();
        if (src == constant("INPUT_SOURCE_DTV")
                || src == constant("INPUT_SOURCE_DTV2")
                || src == constant("INPUT_SOURCE_ATV")) {
            setSource(constant("INPUT_SOURCE_VGA"));
        }
    }

    static boolean select(int number, int type) throws Exception {
        return ((Boolean) chClass.getMethod("selectProgram", Integer.TYPE, Integer.TYPE)
                .invoke(ch, number, type)).booleanValue();
    }

    static int currentNumber() {
        try {
            return ((Integer) chClass.getMethod("getCurrentChannelNumber").invoke(ch)).intValue();
        } catch (Throwable th) {
            return -1;
        }
    }

    static List<Program> programs() throws Exception {
        int countType = chClass.getField("PROGRAM_COUNT_ATV_DTV").getInt(null);
        int count = ((Integer) chClass.getMethod("getProgramCount", Integer.TYPE)
                .invoke(ch, countType)).intValue();
        Method info = chClass.getMethod("getProgramInfoByIndex", Integer.TYPE);
        List<Program> out = new ArrayList<Program>();
        for (int i = 0; i < count; i++) {
            Object p = info.invoke(ch, i);
            if (p == null) {
                continue;
            }
            Class<?> cls = p.getClass();
            int serviceType = ((Number) cls.getField("serviceType").get(p)).intValue();
            int number = ((Number) cls.getField("number").get(p)).intValue();
            String name = (String) cls.getField("serviceName").get(p);
            boolean hidden = cls.getField("isHide").getBoolean(p)
                    || cls.getField("isDelete").getBoolean(p);
            if ((serviceType == TYPE_TV || serviceType == TYPE_RADIO)
                    && number < 65000 && !hidden && name != null && !name.trim().isEmpty()) {
                Program program = new Program();
                program.number = number;
                program.type = serviceType;
                program.name = name.trim();
                out.add(program);
            }
        }
        return out;
    }
}
