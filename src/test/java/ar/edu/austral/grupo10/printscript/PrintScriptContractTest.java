package ar.edu.austral.grupo10.printscript;

import ar.edu.austral.grupo10.language.tck.ContractSamples;
import ar.edu.austral.grupo10.language.tck.LanguageContractTest;
import java.util.List;

// El kit de tests de contrato de language-core contra PrintScript: si pasa, Snippet Service puede
// usar este servicio igual que a cualquier otro lenguaje.
class PrintScriptContractTest extends LanguageContractTest {

    @Override
    protected ContractSamples samples() {
        return new ContractSamples(
                "1.1",
                "let x: number = 5;\nprintln(x);",
                "let x: number = ;",
                "println(y);",
                new ContractSamples.Execution(
                        "let name: string = readInput(\"Nombre:\");\nprintln(\"Hola \" + name);",
                        List.of("Juan"),
                        List.of("Hola Juan")),
                // PrintScript no tiene ciclos: no se puede escribir código que no termine.
                null);
    }
}
