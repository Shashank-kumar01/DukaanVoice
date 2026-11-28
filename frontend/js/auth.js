/**
 * Authentication Module for DukaanVoice (Vanilla JS)
 */

import { authApi } from './api.js';

export const getToken = () => localStorage.getItem('dukaanvoice_token');

export const setToken = (token) => {
  if (token) {
    localStorage.setItem('dukaanvoice_token', token);
  } else {
    localStorage.removeItem('dukaanvoice_token');
  }
};

export const getUser = () => {
  const stored = localStorage.getItem('dukaanvoice_user');
  try {
    return stored ? JSON.parse(stored) : null;
  } catch {
    return null;
  }
};

export const setUser = (user) => {
  if (user) {
    localStorage.setItem('dukaanvoice_user', JSON.stringify(user));
  } else {
    localStorage.removeItem('dukaanvoice_user');
  }
};

export const isAuthenticated = () => !!getToken();

export const requireAuth = () => {
  if (!isAuthenticated()) {
    const returnUrl = encodeURIComponent(window.location.pathname + window.location.search);
    window.location.href = `login.html?from=${returnUrl}`;
    return false;
  }
  return true;
};

export const redirectIfAuthenticated = () => {
  if (isAuthenticated()) {
    window.location.href = 'index.html';
    return true;
  }
  return false;
};

export const login = async (email, password) => {
  const res = await authApi.login({ email, password });
  setToken(res.token);
  setUser(res.user);
  return res.user;
};

export const register = async (data) => {
  const res = await authApi.register(data);
  setToken(res.token);
  setUser(res.user);
  return res.user;
};

export const logout = () => {
  setToken(null);
  setUser(null);
  window.location.href = 'login.html';
};
