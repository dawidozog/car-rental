package org.example.model.enums;

/**
 * The kinds of car the rental company stocks.
 *
 * <p>Modelled as an enum because the set is fixed and closed by the domain
 * ("There are 3 types of cars"). If the catalogue ever became dynamic this
 * would become a value object loaded from a repository instead.
 */
public enum CarType {
    SEDAN,
    SUV,
    VAN
}
