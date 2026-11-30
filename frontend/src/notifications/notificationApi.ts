
import { backendUrl } from '../constants.ts'
import { type ApplicationNotification } from '../components/NotificationsDropdown.tsx'

export type Job = {
  id: number
  userId: string
  jobName: string
  company: string
  description: string
  location: string
  category: string
  salary: string
  dateCreated: string
  deadline: string
  archived: boolean
}
export type JobInput = Omit<Job, 'id' | 'userId' | 'dateCreated' | 'archived'>

export async function getNotifications(): Promise<ApplicationNotification[]> {
  const response = await fetch(`${backendUrl}/api/v1/notifications`, {
    credentials: 'include',
    method: 'GET'
  })
  if (!response.ok) {
    if (response.status === 401) throw new Error('Please sign in and try again.')
    if (response.status === 403) throw new Error('You do not have permission to do that.')
    throw new Error('Something went wrong. Please try again.')
  }

  return response.json() as unknown as ApplicationNotification[]
}

export async function readNotifications() {
  const response = await fetch(`${backendUrl}/api/v1/notifications`, {
    credentials: 'include',
    method: 'PUT',
  })
  if (!response.ok) {
    if (response.status === 401) throw new Error('Please sign in and try again.')
    if (response.status === 403) throw new Error('You do not have permission to do that.')
    throw new Error('Something went wrong. Please try again.')
  }
}