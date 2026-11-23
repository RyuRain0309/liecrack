package kr.honestinvestigator.scenario.model;

/** 평면도 격자 위 방의 위치와 크기(격자 칸 단위). */
public record Layout(int x, int y, int w, int h) {

    public int right() {
        return x + w;
    }

    public int bottom() {
        return y + h;
    }

    /** 넓이가 있는 부분이 겹치는지. 변만 맞닿으면 겹치지 않는다. */
    public boolean overlaps(Layout o) {
        return x < o.right() && o.x < right() && y < o.bottom() && o.y < bottom();
    }

    /** 한 변을 길이가 있게 맞대고 있는지(꼭짓점만 닿는 것은 제외). */
    public boolean touches(Layout o) {
        boolean sideBySide = (right() == o.x || o.right() == x)
                && Math.min(bottom(), o.bottom()) - Math.max(y, o.y) > 0;
        boolean stacked = (bottom() == o.y || o.bottom() == y)
                && Math.min(right(), o.right()) - Math.max(x, o.x) > 0;
        return sideBySide || stacked;
    }
}
