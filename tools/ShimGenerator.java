import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.regex.*;

/**
 * Build-time tool. Reads LWJGL's OpenGL classes (GL11..GL46, ARB*, EXT*, KHR*) and writes a forwarding
 * class with the same static API into package supersonic.d3d12.gl. Mods translated by
 * d3d12_translate.py call these classes instead of LWJGL directly, so every OpenGL call of every
 * mod passes through one place where the D3D12 backend can take over.
 *
 * Usage: java ShimGenerator <output source dir> <lwjgl jar> [more jars...]
 */
public class ShimGenerator {
    static final Pattern NAME = Pattern.compile("org/lwjgl/opengl/(GL\\d\\d|(?:ARB|EXT|KHR)\\w+)\\.class");
    static final String SRC = "org.lwjgl.opengl.";

    public static void main(String[] args) throws Exception {
        Path out = Paths.get(args[0]).resolve("supersonic/d3d12/gl");
        Files.createDirectories(out);
        List<URL> urls = new ArrayList<>();
        TreeSet<String> names = new TreeSet<>();
        for (int i = 1; i < args.length; i++) {
            urls.add(Paths.get(args[i]).toUri().toURL());
            try (JarFile jar = new JarFile(args[i])) {
                for (Enumeration<JarEntry> e = jar.entries(); e.hasMoreElements(); ) {
                    Matcher m = NAME.matcher(e.nextElement().getName());
                    if (m.matches()) names.add(m.group(1));
                }
            }
        }
        URLClassLoader cl = new URLClassLoader(urls.toArray(new URL[0]), ShimGenerator.class.getClassLoader());
        int classes = 0, methods = 0, fields = 0;
        for (String name : names) {
            Class<?> c;
            try {
                c = Class.forName(SRC + name, false, cl);
            } catch (Throwable t) {
                System.err.println("skip " + name + ": " + t);
                continue;
            }
            StringBuilder sb = new StringBuilder();
            sb.append("package supersonic.d3d12.gl;\n\n");
            sb.append("/** Generated forwarder for ").append(SRC).append(name).append(". Do not edit. */\n");
            sb.append("public final class ").append(name).append(" {\n");
            sb.append("    private ").append(name).append("() {}\n");
            sb.append("    static { supersonic.d3d12.D3D12Backend.init(); }\n\n");

            TreeMap<String, String> constants = new TreeMap<>();
            for (Field f : c.getFields()) {
                int mod = f.getModifiers();
                Class<?> t = f.getType();
                if (Modifier.isStatic(mod) && Modifier.isFinal(mod) && (t.isPrimitive() || t == String.class)) {
                    constants.put(f.getName(), "    public static final " + t.getName() + " " + f.getName()
                            + " = " + SRC + name + "." + f.getName() + ";\n");
                }
            }
            for (String line : constants.values()) sb.append(line);
            fields += constants.size();
            sb.append("\n");

            TreeMap<String, String> fns = new TreeMap<>();
            for (Method m : c.getMethods()) {
                if (!Modifier.isStatic(m.getModifiers()) || m.isSynthetic() || m.isBridge()) continue;
                String sig = signature(m);
                if (sig != null) fns.putIfAbsent(m.getName() + Arrays.toString(m.getParameterTypes()), sig + body(m, name));
            }
            for (String fn : fns.values()) sb.append(fn);
            methods += fns.size();
            sb.append("}\n");
            Files.writeString(out.resolve(name + ".java"), sb.toString());
            classes++;
        }
        System.out.println("shim: " + classes + " classes, " + methods + " methods, " + fields + " constants");
    }

    static String typeName(Class<?> t) {
        if (t.isArray()) return typeName(t.getComponentType()) + "[]";
        if (t.isPrimitive()) return t.getName();
        if (!Modifier.isPublic(t.getModifiers())) return null;
        return t.getCanonicalName();
    }

    static String signature(Method m) {
        String ret = m.getReturnType() == void.class ? "void" : typeName(m.getReturnType());
        if (ret == null) return null;
        StringBuilder p = new StringBuilder();
        Class<?>[] types = m.getParameterTypes();
        for (int i = 0; i < types.length; i++) {
            String t = typeName(types[i]);
            if (t == null) return null;
            if (i == types.length - 1 && m.isVarArgs() && t.endsWith("[]")) t = t.substring(0, t.length() - 2) + "...";
            if (i > 0) p.append(", ");
            p.append(t).append(" p").append(i);
        }
        return "    public static " + ret + " " + m.getName() + "(" + p + ")";
    }

    static String body(Method m, String cls) {
        StringBuilder a = new StringBuilder();
        for (int i = 0; i < m.getParameterCount(); i++) a.append(i > 0 ? ", " : "").append("p").append(i);
        String call = SRC + cls + "." + m.getName() + "(" + a + ");";
        return " { " + (m.getReturnType() == void.class ? "" : "return ") + call + " }\n";
    }
}
