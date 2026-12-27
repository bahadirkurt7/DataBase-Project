// Owner: Bahadır Kurt
package com.movielens.project;

import java.math.BigDecimal;

record MovieRating(BigDecimal score, String review, boolean spoilers) {
    MovieRating validated() {
        if (score == null || score.compareTo(new BigDecimal("0.5")) < 0
                || score.compareTo(BigDecimal.valueOf(5)) > 0
                || score.remainder(new BigDecimal("0.5")).signum() != 0) {
            throw new IllegalArgumentException("0,5 ile 5 arasında yarım puanlık adımlarla seçim yapın.");
        }
        String text = review == null ? "" : review.strip();
        if (text.codePointCount(0, text.length()) > 2000) {
            throw new IllegalArgumentException("Yorum en fazla 2.000 karakter olabilir.");
        }
        return new MovieRating(score, text.isEmpty() ? null : text, !text.isEmpty() && spoilers);
    }
}
