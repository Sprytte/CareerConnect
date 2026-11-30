import { useState, useEffect } from 'react';
import { getNotifications, readNotifications } from '../notifications/notificationApi';
import '../styles/App.css'
import '../styles/Notification.css'
import NotifBell from '../assets/notification-outline-badged.svg';
import ListGroup from 'react-bootstrap/ListGroup';

export type NotificationType = 'STATUS_UPDATE' | 'DEADLINE' | 'NEW_APPLICATION' | 'INTERVIEW';

export type ApplicationNotification = {
    id: number;
    userId: string;
    jobName: string;
    jobPostingId: number;
    notificationType: NotificationType;
    dateSent: string;
    read: boolean;
}

const NotificationDropdown = () => {
    const [notifications, setNotifications] = useState<ApplicationNotification[]>([]);
    const [showNotifs, setShowNotifs] = useState(false);
    const [initialRead, setInitialRead] = useState(false);
    useEffect(() => {
        getNotifications().then(n => setNotifications(n));
      }, []);

    const openNotifcations = () => {
        setShowNotifs(!showNotifs);

        if (!initialRead) {
            setInitialRead(true);
            readNotifications();
        }
    }

    const getNotificationMessage = (notification: ApplicationNotification): string => {
        switch (notification.notificationType) {
            case 'STATUS_UPDATE':
                return `Your application status for '${notification.jobName}' has been updated!`;
            case 'DEADLINE':
                return `The deadline for your saved job '${notification.jobName}' is approaching.`;
            case 'INTERVIEW':
                return `You have an upcoming interview for '${notification.jobName}'`;
            case 'NEW_APPLICATION':
                return `A new application was received for '${notification.jobName}'`
        }
    }

    return (
        <>
        {notifications && notifications.length !== 0 && (
            <div>
                <label onClick={() => openNotifcations()}><img src={NotifBell} width={25}/></label>
                {showNotifs && (<ListGroup className='notif-list'>
                    {notifications.map(notif => (
                        <ListGroup.Item className="notif-item">
                            <div>
                                {getNotificationMessage(notif)}
                            </div>
                        </ListGroup.Item>
                    ))}
                    </ListGroup>)}
            </div>
        )}
        </>
    );
};

export default NotificationDropdown;