package br.com.contai;

import io.quarkus.runtime.Quarkus;
import io.quarkus.runtime.annotations.QuarkusMain;

@QuarkusMain
public class ContaiApplication {

    public static void main(String... args) {
        Quarkus.run(args);
    }
}
