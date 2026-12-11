package org.acme.shop.cross.problem;

/** Planted violation: a Service in a Library module, which holds no Triptych role (not a bean, so CDI stays satisfied). */
public class ProblemCountService {
    public int count(String type) {
        return type.length();
    }
}
