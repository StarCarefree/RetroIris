package cn.star.retroiris.sodium.upload.estimation;

public final class LimitedResourceBudget implements UploadResourceBudget {
    private long duration;
    private long size;

    public LimitedResourceBudget(long duration, long size) {
        this.duration = duration;
        this.size = size;
    }

    @Override
    public boolean isAvailable() {
        return this.duration > 0L && this.size > 0L;
    }

    @Override
    public void consume(long duration, long size) {
        this.duration -= duration;
        this.size -= size;
    }
}
