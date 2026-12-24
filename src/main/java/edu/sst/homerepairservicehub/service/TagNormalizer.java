package edu.sst.homerepairservicehub.service;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

final class TagNormalizer {

    private TagNormalizer() {
    }

    /** Trims tags and drops repeats that differ only by case. */
    static Set<String> normalize(Collection<String> tags) {
        Set<String> result = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String tag : tags) {
            result.add(tag.strip());
        }
        return result;
    }

    /** Copies tags in a stable order, so responses do not vary between reads. */
    static List<String> sorted(Collection<String> tags) {
        return tags.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }
}
