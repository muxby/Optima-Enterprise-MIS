package optima.adapter;

/** GRASP Polymorphism: anything that can render itself as a PrintDocument. */
public interface Printable {
    PrintDocument toPrintDocument();
}
