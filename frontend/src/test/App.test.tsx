import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from '../App';
import { AuthProvider } from '../context/AuthContext';
import { I18nProvider } from '../i18n/I18nProvider';

function renderApp(path = '/') {
  return render(<MemoryRouter initialEntries={[path]}><I18nProvider><AuthProvider><App /></AuthProvider></I18nProvider></MemoryRouter>);
}

describe('NyayaSathi application', () => {
  beforeEach(() => localStorage.clear());

  it('presents the public trust proposition', () => {
    renderApp('/');
    expect(screen.getByRole('heading', { name: /legal help that speaks/i })).toBeInTheDocument();
    expect(screen.getByText(/private by design/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /ask a legal question/i })).toHaveAttribute('href', '/login?mode=create');
  });

  it('protects citizen routes until explicit sign in', () => {
    renderApp('/app');
    expect(screen.getByRole('heading', { name: /sign in securely/i })).toBeInTheDocument();
  });

  it('supports the demo OTP flow', async () => {
    const user = userEvent.setup();
    renderApp('/login');
    await user.type(screen.getByPlaceholderText('10-digit number'), '9876543210');
    await user.click(screen.getByRole('button', { name: /continue securely/i }));
    expect(screen.getByText(/enter 6-digit otp/i)).toBeInTheDocument();
  });
});
