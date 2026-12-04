package cn.star.retroiris.sodium.upload.estimation;

public record UploadDuration(long uploadDuration, long size)
        implements Abstract2DLinearEstimator.DataPair<Void> {
    @Override
    public long x() {
        return this.size;
    }

    @Override
    public long y() {
        return this.uploadDuration;
    }

    @Override
    public Void category() {
        return null;
    }
}
