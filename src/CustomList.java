public interface CustomList<T> extends Iterable<T> {
    void add(T element);              // Insert at end
    void add(int index, T element);   // Insert at specific index
    T get(int index);                 // Retrieve element at index
    T remove(int index);              // Remove and return element at index
    int size();                       // Return current number of elements
    void clear();                     // Reset list
}
