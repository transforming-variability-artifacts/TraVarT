package at.jku.cps.travart.core.helpers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.logicng.formulas.Formula;
import org.logicng.formulas.FormulaFactory;
import org.logicng.io.parsers.ParserException;
import org.logicng.io.parsers.PropositionalParser;

import at.jku.cps.travart.core.factory.impl.CoreModelFactory;
import at.jku.cps.travart.core.io.UVLDeserializer;
import at.jku.cps.travart.core.io.UVLSerializer;
import at.jku.cps.travart.core.optimize.DefaultCoreModelOptimizer;
import at.jku.cps.travart.core.common.IModelOptimizer.STRATEGY;
import de.vill.model.FeatureModel;
import de.vill.model.constraint.Constraint;

/** And/or constraints can have more than two parts. None of them may get lost. */
class ConstraintPartsTest {

	private static final String MODEL = """
			features
			    Root
			        optional
			            A
			            B
			            C
			            D
			constraints
			    %s
			""";

	private static FeatureModel parse(final String constraint) throws Exception {
		return new UVLDeserializer().deserialize(MODEL.formatted(constraint), UVLSerializer.UVL_FORMAT);
	}

	private static Constraint constraint(final String constraint) throws Exception {
		return parse(constraint).getOwnConstraints().get(0);
	}

	private static Formula formula(final String text, final FormulaFactory factory) throws ParserException {
		return new PropositionalParser(factory).parse(text.replace("!", "~"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"A | B | C", "A & B & C", "A | B | C | D", "A & B & C & D", "(A | B | C) & (B | D)",
			"A & B | C & D | !A", "A => B | C | D", "A & B & C => D", "A <=> B | C | D", "!(A | B | C)",
			"(A => B) & (B => C) & (C => D)", "A => !B"})
	void keepsMeaningInBothDirections(final String text) throws Exception {
		final FormulaFactory factory = new FormulaFactory();
		final Formula expected = formula(text, factory);
		final Formula actual = TraVarTUtils.buildFormulaFromConstraint(constraint(text), factory);
		assertTrue(expected.isEquivalentTo(actual), () -> text + " became " + actual);

		final Constraint back = TraVarTUtils.buildConstraintFromFormula(actual);
		assertTrue(expected.isEquivalentTo(TraVarTUtils.buildFormulaFromConstraint(back, factory)),
				() -> text + " became " + back);
		final Formula reread = TraVarTUtils.buildFormulaFromConstraint(constraint(back.toString()), factory);
		assertTrue(expected.isEquivalentTo(reread), () -> text + " was written as " + back);
	}

	@ParameterizedTest
	@CsvSource({"A | B | C,A | B,C", "A & B & C & D,A & B & C,D", "A | B,A,B", "A => B,A,B"})
	void splitsIntoLeftAndRight(final String text, final String left, final String right) throws Exception {
		final Constraint constraint = constraint(text);
		assertEquals(left, TraVarTUtils.getLeftConstraint(constraint).toString());
		assertEquals(right, TraVarTUtils.getRightConstraint(constraint).toString());
	}

	@Test
	void literalsHaveNoSides() throws Exception {
		assertNull(TraVarTUtils.getLeftConstraint(constraint("A")));
		assertNull(TraVarTUtils.getRightConstraint(constraint("!A")));
	}

	@Test
	void excludesNeedsExactlyTwoFeatures() throws Exception {
		assertTrue(TraVarTUtils.isSingleFeatureExcludes(constraint("!A | !B")));
		assertFalse(TraVarTUtils.isSingleFeatureExcludes(constraint("!A | B | !C")));
	}

	@Test
	void findsParsedConstraintByName() throws Exception {
		final FeatureModel model = parse("A => B");
		final CoreModelFactory factory = CoreModelFactory.getInstance();
		final Constraint sameByName = factory.createImplicationConstraint(factory.createLiteralConstraint("A"),
				factory.createLiteralConstraint("B"));
		assertTrue(TraVarTUtils.hasOwnConstraint(model, sameByName));
		TraVarTUtils.removeOwnConstraint(model, sameByName);
		assertEquals(List.of(), model.getOwnConstraints());
	}

	@Test
	void sumsBecomeArithmeticConstraints() throws Exception {
		final FormulaFactory factory = new FormulaFactory();
		final Formula atMostOne = factory.amo(factory.variable("A"), factory.variable("B"), factory.variable("C"));
		final Constraint constraint = TraVarTUtils.buildConstraintFromFormula(atMostOne);
		assertEquals("(A + B) + C <= 1", constraint.toString());
		assertEquals(constraint.toString(), constraint(constraint.toString()).toString());

		final Formula exactlyOne = factory.exo(factory.variable("A"), factory.variable("B"));
		assertEquals("A + B == 1", TraVarTUtils.buildConstraintFromFormula(exactlyOne).toString());
	}

	@Test
	void optimizerKeepsConstraintWithAlternatives() throws Exception {
		final FeatureModel model = new UVLDeserializer().deserialize("""
				features
				    Root
				        mandatory
				            A
				        optional
				            B
				            C
				constraints
				    A => B | C
				""", UVLSerializer.UVL_FORMAT);
		DefaultCoreModelOptimizer.getInstance().optimize(model, STRATEGY.UNIT_OF_VARIABILITY);
		assertEquals(1, model.getOwnConstraints().size());
		assertTrue(TraVarTUtils.isInGroup(TraVarTUtils.getFeature(model, "C"),
				de.vill.model.Group.GroupType.OPTIONAL));
	}
}
