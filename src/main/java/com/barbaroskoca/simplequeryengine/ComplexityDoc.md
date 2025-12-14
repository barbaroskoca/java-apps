## Performance and Complexity Analysis (Big O)

The complexity highlights why the Filter/Sort heuristic is mandatory for scalability, especially when dealing with large datasets ($N$).

| Operation | Complexity | Rationale |
| :--- | :--- | :--- |
| **Non-Indexed Filter** | $O(N)$ | Linear scan of all $N$ records. |
| **Non-Indexed Sort** | $O(N \log N)$ | Comparison-based sorting algorithm; the primary performance bottleneck.  |
| **Indexed Filter (Lookup)** | $O(1)$ | Direct hash-map lookup is constant time, quickly reducing the starting data set to $K$ records. |
| **Indexed Sort (Final)** | $O(K \log K)$ | Sorting is applied only to the much smaller result set $K$ ($\text{where } K \ll N$). |
| **Total Optimized Query** | **$O(1 + K \log K)$** | **Achieves near-optimal performance, dominated by the size of the result set ($K$).** |