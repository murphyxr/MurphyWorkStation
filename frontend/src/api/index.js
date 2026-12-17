import http from './http'

export const fetchMe = () => http.get('/auth/me')

export const fetchUsers = (params) => http.get('/users', { params })
export const createUser = (data) => http.post('/users', data)
export const updateUser = (id, data) => http.put(`/users/${id}`, data)
export const removeUser = (id) => http.delete(`/users/${id}`)
