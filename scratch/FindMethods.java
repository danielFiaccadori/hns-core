import java.lang.reflect.Method;
public class FindMethods {
    public static void main(String[] args) throws Exception {
        Class<?> clazz = Class.forName("net.minecraft.world.entity.Entity");
        for (Method m : clazz.getDeclaredMethods()) {
            if (m.getName().toLowerCase().contains("name")) {
                System.out.println(m.getName() + " -> " + m.getReturnType().getName());
            }
        }
    }
}
