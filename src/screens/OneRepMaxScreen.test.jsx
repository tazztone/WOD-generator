import { render, screen, fireEvent } from '@testing-library/react';
import { OneRepMaxScreen } from './OneRepMaxScreen';
import { describe, it, expect, vi } from 'vitest';

describe('OneRepMaxScreen', () => {
  const mockProps = {
    lang: 'en',
    unit: 'kg',
    onBack: vi.fn(),
  };

  it('calculates 1RM when weight and reps are entered', () => {
    render(<OneRepMaxScreen {...mockProps} />);

    const weightInput = screen.getByLabelText(/weight/i);
    const repsInput = screen.getByLabelText(/reps/i);

    fireEvent.change(weightInput, { target: { value: '100' } });
    fireEvent.change(repsInput, { target: { value: '5' } });

    // Using Epley formula: 100 * (1 + 5/30) = 116.66 -> 117
    expect(screen.getByText(/estimated 1 rep max/i)).toBeInTheDocument();
    expect(screen.getAllByText('117').length).toBeGreaterThan(0);
  });

  it('renders percentages grid when 1RM is calculated', () => {
    render(<OneRepMaxScreen {...mockProps} />);
    fireEvent.change(screen.getByLabelText(/weight/i), { target: { value: '100' } });
    fireEvent.change(screen.getByLabelText(/reps/i), { target: { value: '1' } });

    expect(screen.getByText('95%')).toBeInTheDocument();
    expect(screen.getByText('90%')).toBeInTheDocument();
    expect(screen.getByText('85%')).toBeInTheDocument();

    expect(screen.getByText('1 Rep')).toBeInTheDocument();
    expect(screen.getByText('2 Reps')).toBeInTheDocument();
    expect(screen.getByText('4 Reps')).toBeInTheDocument();
  });

  it('renders localized reps for German in percentage cards', () => {
    render(<OneRepMaxScreen {...mockProps} lang="de" />);
    fireEvent.change(screen.getByLabelText(/gewicht/i), { target: { value: '100' } });
    fireEvent.change(screen.getByLabelText(/wiederholungen/i), { target: { value: '1' } });

    expect(screen.getByText('Prozentsätze')).toBeInTheDocument();
    expect(screen.getByText('1 Wdh.')).toBeInTheDocument();
    expect(screen.getByText('2 Wdh.')).toBeInTheDocument();
    expect(screen.getByText('4 Wdh.')).toBeInTheDocument();
  });

  it('renders high reps warning when reps > 10', () => {
    render(<OneRepMaxScreen {...mockProps} />);
    fireEvent.change(screen.getByLabelText(/weight/i), { target: { value: '100' } });
    fireEvent.change(screen.getByLabelText(/reps/i), { target: { value: '12' } });

    expect(screen.getByText(/estimates above 10 reps lose accuracy/i)).toBeInTheDocument();
  });

  it('does not render high reps warning when reps <= 10', () => {
    render(<OneRepMaxScreen {...mockProps} />);
    fireEvent.change(screen.getByLabelText(/weight/i), { target: { value: '100' } });
    fireEvent.change(screen.getByLabelText(/reps/i), { target: { value: '10' } });

    expect(screen.queryByText(/estimates above 10 reps lose accuracy/i)).not.toBeInTheDocument();
  });

  it('triggers onTooltip when formula info button is clicked', () => {
    const onTooltip = vi.fn();
    render(<OneRepMaxScreen {...mockProps} onTooltip={onTooltip} />);

    const infoButton = screen.getByRole('button', { name: /formula info/i });
    fireEvent.click(infoButton);

    expect(onTooltip).toHaveBeenCalledTimes(1);
    expect(onTooltip).toHaveBeenCalledWith(expect.anything(), expect.stringContaining('Epley'));
  });
});
