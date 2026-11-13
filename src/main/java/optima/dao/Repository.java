package optima.dao;

import java.util.List;

/** GRASP Protected Variations: the persistence contract every DAO offers to the controllers. */
public interface Repository<T, ID> {
    T findById(ID id);

    List<T> findAll();

    void save(T entity);

    void update(T entity);
}
