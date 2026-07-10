import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Modal, Progress } from './ui';

describe('shared accessible components', () => {
  it('exposes progress semantics', () => {
    render(<Progress value={65} label="Guide progress" />);
    expect(screen.getByRole('progressbar', { name: 'Guide progress' })).toHaveAttribute('aria-valuenow', '65');
  });

  it('closes a modal with Escape', async () => {
    const onClose = vi.fn();
    render(<Modal open title="Review document" onClose={onClose}><p>Details</p></Modal>);
    expect(screen.getByRole('dialog', { name: 'Review document' })).toBeInTheDocument();
    await userEvent.keyboard('{Escape}');
    expect(onClose).toHaveBeenCalledOnce();
  });
});
