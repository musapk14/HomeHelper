package model;
public abstract class Entity {

    /** Returns the primary-key identifier of this entity. */
    public abstract String getId();

    /** Every subclass already overrides toString() — this enforces the contract. */
    @Override
    public abstract String toString();
}