/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Prankur Agarwal
 *     @author Kevin Feichtinger
 *
 * Implements a helper to build and maintain the core model.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.core.helpers;

import java.util.Objects;

import de.vill.model.building.VariableReference;

/**
 * Refers to a feature or an attribute by its name only. UVL constraints hold a
 * reference instead of a name, but transformations create constraints before the
 * feature itself exists, or without knowing the feature model.
 *
 * @param identifier
 *            the name as it is written in UVL, without quotes, e.g.
 *            <code>Engine</code> or <code>Engine.power</code>
 */
public record NamedReference(String identifier) implements VariableReference {

	public NamedReference {
		Objects.requireNonNull(identifier);
	}

	@Override
	public String getIdentifier() {
		return identifier;
	}
}
