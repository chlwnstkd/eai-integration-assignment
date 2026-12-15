package com.example.eai.parser;

public class XmlNormalizer {

    public String normalize(String xmlFragment) {

        if (xmlFragment == null || xmlFragment.isBlank()) {
            throw new IllegalArgumentException(
                    "XML fragment is empty."
            );
        }

        return "<ROOT>\n"
                + xmlFragment
                + "\n</ROOT>";
    }
}