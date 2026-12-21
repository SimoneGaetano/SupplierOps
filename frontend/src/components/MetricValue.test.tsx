import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { MetricValue } from './MetricValue';

describe('MetricValue', () => {
  it('mostra «—» quando il denominatore è zero (valore null), mai 0', () => {
    render(<MetricValue kind="rate" value={null} numerator={0} denominator={0} showFraction />);

    expect(screen.getByText('—')).toBeInTheDocument();
    expect(screen.queryByText('0,0%')).not.toBeInTheDocument();
    expect(screen.getByText('0 / 0')).toBeInTheDocument();
  });

  it('formatta un rapporto presente in percentuale', () => {
    render(<MetricValue kind="rate" value={0.75} />);

    expect(screen.getByText('75,0%')).toBeInTheDocument();
  });
});
