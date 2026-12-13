package ar.edu.austral.grupo10.printscript.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.rules.RuleResolver;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import printscript.common.Version;
import printscript.formatter.FormattingRules;

class RulesMapperTest {

    // Sin reglas, el servicio se comporta igual que PrintScript sin archivo de configuración.
    @ParameterizedTest
    @EnumSource(Version.class)
    void formatDefaultsAreTheLibraryDefaults(Version version) {
        var rules = RuleResolver.resolve(RulesMapper.formatCatalog(version), List.of());
        assertEquals(FormattingRules.defaults(), RulesMapper.formattingRules(rules, version));
    }

    // La librería tiene todas las reglas de lint activadas por defecto: el catálogo también.
    @ParameterizedTest
    @EnumSource(Version.class)
    void allLintRulesAreActiveByDefault(Version version) {
        List<RuleDefinition> catalog = RulesMapper.lintCatalog(version);
        var rules = RuleResolver.resolve(catalog, List.of());
        assertEquals(
                catalog.stream().map(RuleDefinition::name).toList(),
                List.copyOf(RulesMapper.lintRules(rules, version).keySet()));
    }

    @Test
    void version10HasNoRulesForFeaturesItDoesNotHave() {
        List<String> lint = names(RulesMapper.lintCatalog(Version.V1_0));
        List<String> format = names(RulesMapper.formatCatalog(Version.V1_0));
        assertFalse(lint.contains(RulesMapper.READ_INPUT_ARGUMENT));
        assertFalse(format.contains(RulesMapper.IF_BRACE_SAME_LINE));
        assertFalse(format.contains(RulesMapper.IF_INDENT_SIZE));
    }

    private static List<String> names(List<RuleDefinition> catalog) {
        return catalog.stream().map(RuleDefinition::name).toList();
    }
}
