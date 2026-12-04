package cn.star.retroiris.sodium.upload.estimation;

public abstract class ExpDecayLinear2DEstimator<C> extends Abstract2DLinearEstimator<
        C,
        ExpDecayLinear2DEstimator.ClearingLinearRegressionBatch<C>,
        ExpDecayLinear2DEstimator.ExpDecayLinearFunction<C>> {
    private final double newDataRatio;
    private final int initialSampleTarget;
    private final int minBatchSize;

    protected ExpDecayLinear2DEstimator(double newDataRatio, int initialSampleTarget,
                                       int minBatchSize, long initialOutput) {
        super(initialOutput);
        this.newDataRatio = newDataRatio;
        this.initialSampleTarget = initialSampleTarget;
        this.minBatchSize = minBatchSize;
    }

    protected static class ClearingLinearRegressionBatch<C> extends LinearRegressionBatch<C> {
        private boolean deferredClear;

        @Override
        public void reset() {
            if (!this.deferredClear) {
                this.clear();
            }
            this.deferredClear = false;
        }

        private boolean checkUpdateDefer(int minBatchSize) {
            if (this.size() < minBatchSize) {
                this.deferredClear = true;
                return true;
            }
            return false;
        }
    }

    @Override
    protected ClearingLinearRegressionBatch<C> createNewDataBatch() {
        return new ClearingLinearRegressionBatch<>();
    }

    protected static class ExpDecayLinearFunction<C>
            extends LinearFunction<C, ClearingLinearRegressionBatch<C>> {
        private final double newDataRatioInv;
        private final int initialSampleTarget;
        private final int minBatchSize;

        private double xMeanOld;
        private double yMeanOld;
        private double covarianceOld;
        private double varianceOld;

        protected ExpDecayLinearFunction(double newDataRatio, int initialSampleTarget,
                                         int minBatchSize, long initialOutput) {
            super(initialOutput);
            this.newDataRatioInv = 1.0 / newDataRatio;
            this.initialSampleTarget = initialSampleTarget;
            this.minBatchSize = minBatchSize;
        }

        @Override
        public void update(ClearingLinearRegressionBatch<C> batch) {
            if (batch.isEmpty() || batch.checkUpdateDefer(this.minBatchSize)) {
                return;
            }

            int newDataSize = batch.size();
            int totalSamples = this.gatheredSamples + newDataSize;
            double oldDataWeight;
            double totalWeight;
            if (totalSamples <= this.initialSampleTarget) {
                totalWeight = totalSamples;
                oldDataWeight = this.gatheredSamples;
                this.gatheredSamples = totalSamples;
            } else {
                oldDataWeight = newDataSize * this.newDataRatioInv - newDataSize;
                totalWeight = oldDataWeight + newDataSize;
            }

            double totalWeightInv = 1.0 / totalWeight;
            long xSum = 0L;
            long ySum = 0L;
            for (DataPair<C> data : batch) {
                xSum += data.x();
                ySum += data.y();
            }

            double xMean = (this.xMeanOld * oldDataWeight + xSum) * totalWeightInv;
            double yMean = (this.yMeanOld * oldDataWeight + ySum) * totalWeightInv;
            double covarianceSum = 0.0;
            double varianceSum = 0.0;
            for (DataPair<C> data : batch) {
                double xDelta = data.x() - xMean;
                double yDelta = data.y() - yMean;
                covarianceSum += xDelta * yDelta;
                varianceSum += xDelta * xDelta;
            }

            if (Math.abs(varianceSum) <= Double.MIN_NORMAL) {
                return;
            }

            covarianceSum += this.covarianceOld * oldDataWeight;
            varianceSum += this.varianceOld * oldDataWeight;
            this.slope = Math.max(0.0, covarianceSum / varianceSum);
            this.yIntercept = yMean - this.slope * xMean;
            this.xMeanOld = xMean;
            this.yMeanOld = yMean;
            this.covarianceOld = covarianceSum * totalWeightInv;
            this.varianceOld = varianceSum * totalWeightInv;
        }
    }

    @Override
    protected ExpDecayLinearFunction<C> createNewModel() {
        return new ExpDecayLinearFunction<>(this.newDataRatio, this.initialSampleTarget,
                this.minBatchSize, this.initialOutput);
    }
}
