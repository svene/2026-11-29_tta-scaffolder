package org.acme.shop.cross.jsonapi;

/** One entry of a 400's body, {@code [{"field": ..., "message": ...}]}: shared by every receiver of the JSON API. */
public record ViolationJson(String field, String message) {
}
