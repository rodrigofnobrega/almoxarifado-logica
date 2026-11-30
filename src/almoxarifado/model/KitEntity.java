package almoxarifado.model;

import java.util.List;

/** Conjunto de itens entregues juntos. Sem itens repetidos e com quantidades positivas (validado no KitService). */
public class KitEntity {
    public record Component(ItemEntity item, int quantity) {
    }

    private final long id;
    private final String name;
    private final List<Component> components;

    public KitEntity(long id, String name, List<Component> components) {
        this.id = id;
        this.name = name;
        this.components = List.copyOf(components);
    }

    public long getId() { return id; }

    public String getName() { return name; }

    public List<Component> getComponents() { return components; }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder("#" + id + " " + name + ":");
        for (Component component : components) {
            text.append(" ").append(component.quantity()).append("x ").append(component.item().getName()).append(";");
        }
        return text.toString();
    }
}
