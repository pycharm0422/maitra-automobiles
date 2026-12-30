package in.maitraautomobiles.store.auth;

/** An email or a mobile number that a person logs in with, always written the same way. See ContactReader. */
record Contact(Kind kind, String value) {
    enum Kind { EMAIL, MOBILE }
}
