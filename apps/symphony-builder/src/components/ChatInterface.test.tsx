import { describe, it, expect } from 'vitest'
import { render, screen } from '@testing-library/react'
import { ChatInterface } from './ChatInterface'
import '@testing-library/jest-dom'

describe('ChatInterface', () => {
  it('renders correctly', () => {
    render(<ChatInterface />)
    expect(screen.getByPlaceholderText('Describe the app you want to build...')).toBeInTheDocument()
  })
})
