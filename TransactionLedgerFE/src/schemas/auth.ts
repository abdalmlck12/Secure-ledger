import { z } from 'zod'

export const loginFormSchema = z.object({
  email: z.string().trim().min(1, 'Email is required').max(254, 'Email is too long').email('Enter a valid email address'),
  password: z
    .string()
    .min(1, 'Password is required')
    .max(72, 'Password is too long')
    .regex(
      /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&#])[A-Za-z\d@$!%*?&#]{8,72}$/,
      'Use 8-72 characters with uppercase, lowercase, a digit, and a special character',
    ),
})
export type LoginFormValues = z.input<typeof loginFormSchema>
export type LoginPayload = z.output<typeof loginFormSchema>

export const loginResponseSchema = z.object({
  accessToken: z.string().min(1),
  tokenType: z.literal('Bearer'),
  expiresInSeconds: z.number().int().positive(),
})
export type LoginResponse = z.infer<typeof loginResponseSchema>

export const tokenClaimsSchema = z.object({
  sub: z.string().uuid(),
  email: z.string().email(),
})
export type TokenClaims = z.infer<typeof tokenClaimsSchema>
