import axios from 'axios';
import { apiDeploymentConfig } from '../services/api/deployment';

const apiClient = axios.create({
    ...apiDeploymentConfig,
    headers: {
        'Content-Type': 'application/json',
    },
});

export default apiClient;
