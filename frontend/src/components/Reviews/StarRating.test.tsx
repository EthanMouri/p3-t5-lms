import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import StarRating from './StarRating';

/**
 * Smoke test that also proves the DOM test stack (jsdom + Testing Library +
 * jest-dom matchers) is wired up. Assertions use the `title` so they don't
 * depend on how the fractional stars are split across spans.
 */
describe('StarRating', () => {
  it('renders the fractional average to one decimal', () => {
    render(<StarRating value={4.27} count={12} />);
    expect(screen.getByTitle('4.3 out of 5')).toBeInTheDocument();
  });

  it('clamps values above five', () => {
    render(<StarRating value={9} count={3} />);
    expect(screen.getByTitle('5.0 out of 5')).toBeInTheDocument();
  });

  it('shows a no-ratings state when the count is zero', () => {
    render(<StarRating value={4} count={0} />);
    expect(screen.getByText('No ratings yet')).toBeInTheDocument();
  });
});
