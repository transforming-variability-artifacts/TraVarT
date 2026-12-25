package at.jku.cps.travart.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import at.jku.cps.travart.core.factory.impl.CoreModelFactory;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.core.io.UVLDeserializer;
import at.jku.cps.travart.core.io.UVLSerializer;
import de.vill.model.FeatureModel;

class FeatureModelStatisticsTest {

	private static final String MODEL = """
			features
			    Root
			        optional
			            A
			            B
			            C
			            D
			""";

	private final FeatureModelStatistics statistics = new FeatureModelStatistics();

	private static FeatureModel parse(final String constraints) throws Exception {
		return new UVLDeserializer().deserialize(MODEL + constraints, UVLSerializer.UVL_FORMAT);
	}

	@ParameterizedTest
	@CsvSource({"A", "A => B", "A | B | C | D", "(A & B) => (C | D)", "A <=> B"})
	void countsConstraintOnce(final String constraint) throws Exception {
		assertEquals(1, statistics.getConstraintsCount(parse("constraints\n    " + constraint + "\n")));
	}

	@Test
	void countsAllConstraints() throws Exception {
		assertEquals(0, statistics.getConstraintsCount(parse("")));
		assertEquals(3, statistics.getConstraintsCount(
				parse("constraints\n    A => B\n    C => D\n    A | C\n")));
	}

	@Test
	void countsConstraintsOfFeatures() throws Exception {
		final FeatureModel model = new UVLDeserializer().deserialize("""
				features
				    Root
				        optional
				            A
				            B
				            C {constraints [A => B, B => A]}
				constraints
				    A => C
				""", UVLSerializer.UVL_FORMAT);
		assertEquals(3, statistics.getConstraintsCount(model));
	}

	@Test
	void countDoesNotDependOnHowTheModelWasCreated() throws Exception {
		final FeatureModel model = parse("");
		final CoreModelFactory factory = CoreModelFactory.getInstance();
		TraVarTUtils.addOwnConstraint(model, factory.createImplicationConstraint(
				factory.createLiteralConstraint("A"), factory.createLiteralConstraint("B")));
		assertEquals(1, statistics.getConstraintsCount(model));
		assertEquals(1, statistics.getConstraintsCount(
				new UVLDeserializer().deserialize(model.toString(), UVLSerializer.UVL_FORMAT)));
	}

	@Test
	void logsAllStatistics() throws Exception {
		final FeatureModel read = new UVLDeserializer().deserialize("""
				features
				    Root {abstract}
				        optional
				            A
				                or
				                    A1
				                    A2
				            B
				        mandatory
				            C
				                alternative
				                    C1
				                    C2
				                    C3
				constraints
				    A => B
				    A1 | C1
				""", UVLSerializer.UVL_FORMAT);
		final Map<String, Object> expected = Map.of("Root Name", "Root", "#Features", 9, "#Abstract Features", 1,
				"#Mandatory Features", 2, "#Optional Features", 2, "#Or groups", 1, "#Xor groups", 1, "#Constraints", 2,
				"Tree height", 2);
		assertEquals(expected, log(read));

		// A model that was built by a transformation has no complete feature map
		read.getFeatureMap().clear();
		assertEquals(expected, log(read));
	}

	private Map<String, Object> log(final FeatureModel model) {
		final Map<String, Object> values = new HashMap<>();
		final Logger logger = (Logger) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Logger.class},
				(proxy, method, args) -> {
					values.put(((String) args[1]).replace(": {}", ""), args[2]);
					return null;
				});
		statistics.logModelStatistics(logger, model);
		return values;
	}
}
