package in.maitraautomobiles.store.auth;

interface CodeGenerator {
    /** Makes the next code, always six digits. */
    String next();

    /** True only when every code is the same, in development. The page then shows the code. */
    boolean fixed();
}
