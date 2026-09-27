import java.lang.reflect.Method;
import net.minecraft.client.model.geom.ModelPart;

public class Scratch {
    public static void main(String[] args) throws Exception {
        System.out.println("Methods in ModelPart:");
        for (Method m : ModelPart.class.getDeclaredMethods()) {
            if (m.getName().equals("render") || m.getName().equals("m_104306_")) {
                System.out.print(m.getName() + "(");
                Class<?>[] params = m.getParameterTypes();
                for (int i = 0; i < params.length; i++) {
                    System.out.print(params[i].getName());
                    if (i < params.length - 1) System.out.print(", ");
                }
                System.out.println(")");
            }
        }
    }
}
