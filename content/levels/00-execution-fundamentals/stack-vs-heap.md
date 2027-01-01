## Where does a method call live?

Each thread has a **stack**. Invoking a method creates a frame with local variables and an operand stack. Returning removes that frame. A local variable may hold a primitive value or a reference to an object.

## Follow the reference

The **heap** holds objects and arrays in the JVM memory model. In ThreadLab each task captures its own input array. The task can run on a worker after the method that created it has returned. The array remains reachable through the task.

## Common mistake

A local reference can point to a shared mutable object. Making the reference final prevents reassignment but still allows changes to array elements.

## Takeaway

Draw the reference and its target separately. Ask who can reach the target and who can write to it.
