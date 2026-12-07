package ar.edu.austral.grupo10.printscript;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class PrintScriptControllerTest {

    @Autowired private MockMvc mvc;

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void validSnippetIsValid() throws Exception {
        send("/validate", "{\"content\":\"let x: number = 5;\\nprintln(x);\",\"version\":\"1.0\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    void invalidSnippetReturnsErrorsWithLineAndColumn() throws Exception {
        send("/validate", "{\"content\":\"let x: number = ;\",\"version\":\"1.0\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].line").value(1))
                .andExpect(jsonPath("$.errors[0].column").isNumber());
    }

    @Test
    void unknownVersionIsBadRequest() throws Exception {
        send("/validate", "{\"content\":\"println(1);\",\"version\":\"9.9\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void lintUsesDefaultRulesWhenNoneAreSent() throws Exception {
        send("/lint", "{\"content\":\"let my_var: number = 1;\",\"version\":\"1.0\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violations.length()").value(1));
    }

    @Test
    void lintRespectsTheRulesItReceives() throws Exception {
        String rules =
                "[{\"name\":\"identifier_format\",\"enabled\":true,\"value\":\"snake case\"}]";
        send(
                        "/lint",
                        "{\"content\":\"let my_var: number = 1;\",\"version\":\"1.0\",\"rules\":"
                                + rules
                                + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violations.length()").value(0));
    }

    @Test
    void formatReturnsFormattedContent() throws Exception {
        String rules =
                "[{\"name\":\"assignment_space_before_equals\",\"enabled\":true,\"value\":\"true\"},"
                        + "{\"name\":\"assignment_space_after_equals\",\"enabled\":true,\"value\":\"true\"},"
                        + "{\"name\":\"single_space_separation\",\"enabled\":true,\"value\":null},"
                        + "{\"name\":\"println_new_lines_after_call\",\"enabled\":true,\"value\":\"0\"},"
                        + "{\"name\":\"if_indent_size\",\"enabled\":true,\"value\":\"4\"}]";
        send(
                        "/format",
                        "{\"content\":\"let x:number=5;\",\"version\":\"1.0\",\"rules\":"
                                + rules
                                + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isString());
    }

    @Test
    void formatWithDefaultRules() throws Exception {
        send("/format", "{\"content\":\"let x:number=5;\",\"version\":\"1.1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isString());
    }

    @Test
    void formatRejectsInvalidSnippet() throws Exception {
        send("/format", "{\"content\":\"let x: number = ;\",\"version\":\"1.0\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void executeConsumesInputsInOrder() throws Exception {
        send(
                        "/execute",
                        "{\"content\":\"let name: string = readInput(\\\"Nombre:\\\");\\n"
                                + "println(\\\"Hola \\\" + name);\",\"version\":\"1.1\","
                                + "\"inputs\":[\"Juan\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outputs[0]").value("Hola Juan"))
                .andExpect(jsonPath("$.error").isEmpty());
    }

    @Test
    void executeReportsMissingInputs() throws Exception {
        send(
                        "/execute",
                        "{\"content\":\"let name: string = readInput(\\\"Nombre:\\\");\","
                                + "\"version\":\"1.1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error").isString());
    }

    @Test
    void executeReportsRuntimeErrors() throws Exception {
        send("/execute", "{\"content\":\"println(y);\",\"version\":\"1.0\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error").isString());
    }

    @Test
    void testPassesWhenOutputsMatch() throws Exception {
        send(
                        "/test",
                        "{\"content\":\"println(1 + 1);\",\"version\":\"1.0\","
                                + "\"expectedOutputs\":[\"2\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passed").value(true));
    }

    @Test
    void testFailsWhenOutputsDiffer() throws Exception {
        send(
                        "/test",
                        "{\"content\":\"println(1 + 1);\",\"version\":\"1.0\","
                                + "\"expectedOutputs\":[\"3\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passed").value(false))
                .andExpect(jsonPath("$.outputs[0]").value("2"));
    }

    @Test
    void rulesCatalogsAreAvailable() throws Exception {
        mvc.perform(get("/rules/lint"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("identifier_format"));
        mvc.perform(get("/rules/format"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8));
    }
}
